package com.eyestore.inventory;

import com.eyestore.audit.AuditService;
import com.eyestore.common.BusinessException;
import com.eyestore.common.ErrorCode;
import com.eyestore.config.AppProperties;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class InventoryService {
    private final InventoryRepository inventoryRepository;
    private final InventoryReservationRepository reservationRepository;
    private final InventoryMovementRepository movementRepository;
    private final AuditService auditService;
    private final AppProperties properties;

    public InventoryService(
            InventoryRepository inventoryRepository,
            InventoryReservationRepository reservationRepository,
            InventoryMovementRepository movementRepository,
            AuditService auditService,
            AppProperties properties
    ) {
        this.inventoryRepository = inventoryRepository;
        this.reservationRepository = reservationRepository;
        this.movementRepository = movementRepository;
        this.auditService = auditService;
        this.properties = properties;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Instant reserveStock(String orderId, String productId, int requestedQuantity, String actorId) {
        if (requestedQuantity <= 0) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                    "Số lượng đặt mua phải lớn hơn 0.");
        }
        Inventory inv = inventoryRepository.findByProductIdForUpdate(productId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND,
                        "Không tìm thấy dữ liệu kho cho sản phẩm " + productId));

        int available = inv.getAvailableQuantity();
        if (requestedQuantity > available) {
            throw new BusinessException(
                    HttpStatus.CONFLICT,
                    ErrorCode.OUT_OF_STOCK,
                    "Rất tiếc! Số lượng sản phẩm hiện không đủ để đáp ứng yêu cầu của bạn. " +
                            "Sản phẩm hiện chỉ còn " + available + " sản phẩm có thể đặt mua. Vui lòng điều chỉnh số lượng.",
                    Map.of("productId", productId, "requestedQuantity", requestedQuantity, "availableQuantity", available)
            );
        }

        int reservedBefore = inv.getReservedQuantity();
        int reservedAfter = reservedBefore + requestedQuantity;
        inv.setReservedQuantity(reservedAfter);
        inv.setUpdatedAt(Instant.now());
        inventoryRepository.save(inv);

        Instant expiresAt = Instant.now().plus(properties.getInventory().getReservationTtlMinutes(), ChronoUnit.MINUTES);
        InventoryReservation res = new InventoryReservation();
        res.setId(UUID.randomUUID().toString());
        res.setOrderId(orderId);
        res.setProductId(productId);
        res.setQuantity(requestedQuantity);
        res.setStatus(ReservationStatus.ACTIVE);
        res.setExpiresAt(expiresAt);
        reservationRepository.save(res);

        recordMovement(productId, orderId, MovementType.RESERVE, requestedQuantity,
                inv.getStockOnHand(), inv.getStockOnHand(), reservedBefore, reservedAfter,
                "Giữ chỗ kho khi tạo đơn hàng", actorId);
        return expiresAt;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void releaseReservations(String orderId, ReservationStatus targetStatus, String reason, String actorId) {
        List<InventoryReservation> active = reservationRepository.findByOrderIdAndStatus(orderId, ReservationStatus.ACTIVE);
        for (InventoryReservation res : active) {
            Inventory inv = inventoryRepository.findByProductIdForUpdate(res.getProductId())
                    .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Thiếu bản ghi kho."));

            int reservedBefore = inv.getReservedQuantity();
            int reservedAfter = Math.max(0, reservedBefore - res.getQuantity());
            inv.setReservedQuantity(reservedAfter);
            inv.setUpdatedAt(Instant.now());
            inventoryRepository.save(inv);

            res.setStatus(targetStatus);
            res.setUpdatedAt(Instant.now());
            reservationRepository.save(res);

            MovementType type = targetStatus == ReservationStatus.EXPIRED
                    ? MovementType.EXPIRE_RELEASE : MovementType.RELEASE;
            recordMovement(res.getProductId(), orderId, type, -res.getQuantity(),
                    inv.getStockOnHand(), inv.getStockOnHand(), reservedBefore, reservedAfter, reason, actorId);
        }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void fulfillReservations(String orderId, String actorId) {
        List<InventoryReservation> active = reservationRepository.findByOrderIdAndStatus(orderId, ReservationStatus.ACTIVE);
        for (InventoryReservation res : active) {
            Inventory inv = inventoryRepository.findByProductIdForUpdate(res.getProductId())
                    .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Thiếu bản ghi kho."));

            int stockBefore = inv.getStockOnHand();
            int reservedBefore = inv.getReservedQuantity();
            int stockAfter = Math.max(0, stockBefore - res.getQuantity());
            int reservedAfter = Math.max(0, reservedBefore - res.getQuantity());

            inv.setStockOnHand(stockAfter);
            inv.setReservedQuantity(reservedAfter);
            inv.setUpdatedAt(Instant.now());
            inventoryRepository.save(inv);

            res.setStatus(ReservationStatus.FULFILLED);
            res.setUpdatedAt(Instant.now());
            reservationRepository.save(res);

            recordMovement(res.getProductId(), orderId, MovementType.FULFILL, -res.getQuantity(),
                    stockBefore, stockAfter, reservedBefore, reservedAfter,
                    "Xuất kho hoàn tất giao hàng", actorId);
        }
    }

    @Transactional
    public Inventory adjustStock(String productId, int newStockOnHand, String reason, String actorId, String actorRole) {
        if (newStockOnHand < 0) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                    "Số lượng tồn kho không được âm.");
        }
        if (reason == null || reason.trim().length() < 3) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                    "Bắt buộc nhập lý do điều chỉnh kho (tối thiểu 3 ký tự).");
        }
        Inventory inv = inventoryRepository.findByProductIdForUpdate(productId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Không tìm thấy sản phẩm trong kho."));

        if (newStockOnHand < inv.getReservedQuantity()) {
            throw new BusinessException(HttpStatus.CONFLICT, ErrorCode.INSUFFICIENT_AVAILABLE_STOCK,
                    "Không thể giảm tồn kho xuống dưới số lượng đã giữ chỗ (" + inv.getReservedQuantity() + ").");
        }

        int stockBefore = inv.getStockOnHand();
        inv.setStockOnHand(newStockOnHand);
        inv.setUpdatedAt(Instant.now());
        inventoryRepository.save(inv);

        recordMovement(productId, null, MovementType.MANUAL_ADJUST, newStockOnHand - stockBefore,
                stockBefore, newStockOnHand, inv.getReservedQuantity(), inv.getReservedQuantity(),
                reason.trim(), actorId);
        auditService.log(actorId, actorRole, "ADJUST_INVENTORY", "INVENTORY", productId,
                String.valueOf(stockBefore), String.valueOf(newStockOnHand), reason.trim());
        return inv;
    }

    private void recordMovement(
            String productId, String orderId, MovementType type, int delta,
            int stockBefore, int stockAfter, int reservedBefore, int reservedAfter,
            String reason, String actorId
    ) {
        InventoryMovement m = new InventoryMovement();
        m.setId(UUID.randomUUID().toString());
        m.setProductId(productId);
        m.setOrderId(orderId);
        m.setMovementType(type);
        m.setQuantityDelta(delta);
        m.setStockBefore(stockBefore);
        m.setStockAfter(stockAfter);
        m.setReservedBefore(reservedBefore);
        m.setReservedAfter(reservedAfter);
        m.setReason(reason);
        m.setActorId(actorId);
        movementRepository.save(m);
    }
}
