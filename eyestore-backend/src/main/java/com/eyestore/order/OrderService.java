package com.eyestore.order;

import com.eyestore.audit.AuditService;
import com.eyestore.cart.CartService;
import com.eyestore.common.BusinessException;
import com.eyestore.common.ErrorCode;
import com.eyestore.inventory.InventoryReservation;
import com.eyestore.inventory.InventoryReservationRepository;
import com.eyestore.inventory.InventoryService;
import com.eyestore.inventory.ReservationStatus;
import com.eyestore.notification.NotificationService;
import com.eyestore.order.dto.OrderDtos.*;
import com.eyestore.payment.PaymentProviderType;
import com.eyestore.payment.PaymentRepository;
import com.eyestore.payment.PaymentStatus;
import com.eyestore.product.Product;
import com.eyestore.product.ProductImage;
import com.eyestore.product.ProductImageRepository;
import com.eyestore.product.ProductRepository;
import com.eyestore.product.ProductStatus;
import com.eyestore.shipping.*;
import com.eyestore.user.User;
import com.eyestore.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.*;

@Service
public class OrderService {
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final OrderStatusHistoryRepository historyRepository;
    private final ProductRepository productRepository;
    private final ProductImageRepository imageRepository;
    private final InventoryService inventoryService;
    private final InventoryReservationRepository reservationRepository;
    private final ShippingService shippingService;
    private final ShipmentRepository shipmentRepository;
    private final ShippingAddressSnapshotRepository addressSnapshotRepository;
    private final ShippingStatusHistoryRepository shippingHistoryRepository;
    private final PaymentRepository paymentRepository;
    private final CartService cartService;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final OrderStateMachine stateMachine;
    private final UserRepository userRepository;
    private final SecureRandom random = new SecureRandom();

    public OrderService(
            OrderRepository orderRepository,
            OrderItemRepository orderItemRepository,
            OrderStatusHistoryRepository historyRepository,
            ProductRepository productRepository,
            ProductImageRepository imageRepository,
            InventoryService inventoryService,
            InventoryReservationRepository reservationRepository,
            ShippingService shippingService,
            ShipmentRepository shipmentRepository,
            ShippingAddressSnapshotRepository addressSnapshotRepository,
            ShippingStatusHistoryRepository shippingHistoryRepository,
            PaymentRepository paymentRepository,
            CartService cartService,
            NotificationService notificationService,
            AuditService auditService,
            OrderStateMachine stateMachine,
            UserRepository userRepository
    ) {
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.historyRepository = historyRepository;
        this.productRepository = productRepository;
        this.imageRepository = imageRepository;
        this.inventoryService = inventoryService;
        this.reservationRepository = reservationRepository;
        this.shippingService = shippingService;
        this.shipmentRepository = shipmentRepository;
        this.addressSnapshotRepository = addressSnapshotRepository;
        this.shippingHistoryRepository = shippingHistoryRepository;
        this.paymentRepository = paymentRepository;
        this.cartService = cartService;
        this.notificationService = notificationService;
        this.auditService = auditService;
        this.stateMachine = stateMachine;
        this.userRepository = userRepository;
    }

    @Transactional
    public Order createOrder(String userId, CreateOrderRequest req, String headerIdempotencyKey) {
        String idempotencyKey = (headerIdempotencyKey != null && !headerIdempotencyKey.isBlank())
                ? headerIdempotencyKey.trim()
                : req.idempotencyKey();

        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            Optional<Order> existing = orderRepository.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) {
                return enrichOrder(existing.get());
            }
        }

        if (req.shippingAddress() == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                    "Vui lòng bổ sung đầy đủ thông tin địa chỉ nhận hàng.");
        }

        PaymentProviderType method;
        try {
            method = PaymentProviderType.valueOf(req.paymentMethod().trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                    "Phương thức thanh toán không hợp lệ.");
        }

        String orderId = UUID.randomUUID().toString();
        String orderCode = "EYE-2026-" + String.format("%06d", random.nextInt(1_000_000));

        BigDecimal subtotal = BigDecimal.ZERO;
        List<OrderItem> preparedItems = new ArrayList<>();
        Instant earliestExpiry = null;

        for (OrderItemInput itemIn : req.items()) {
            Product product = productRepository.findById(itemIn.productId())
                    .filter(p -> !p.isDeleted() && p.getStatus() == ProductStatus.ACTIVE)
                    .orElseThrow(() -> new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                            "Sản phẩm " + itemIn.productId() + " hiện không khả dụng."));

            if (itemIn.expectedUnitPrice() != null
                    && itemIn.expectedUnitPrice().compareTo(product.getSalePrice()) != 0) {
                throw new BusinessException(HttpStatus.CONFLICT, ErrorCode.PRICE_CHANGED,
                        "Giá sản phẩm '" + product.getName() + "' vừa thay đổi thành "
                                + product.getSalePrice().toPlainString() + " VND. Vui lòng xác nhận giá mới.",
                        Map.of("productId", product.getId(), "newUnitPrice", product.getSalePrice()));
            }

            Instant resExp = inventoryService.reserveStock(orderId, product.getId(), itemIn.quantity(), userId);
            if (earliestExpiry == null || resExp.isBefore(earliestExpiry)) {
                earliestExpiry = resExp;
            }

            BigDecimal lineTotal = product.getSalePrice().multiply(BigDecimal.valueOf(itemIn.quantity()));
            subtotal = subtotal.add(lineTotal);

            String img = imageRepository.findByProductIdOrderBySortOrderAsc(product.getId())
                    .stream().findFirst().map(ProductImage::getUrl).orElse(null);

            OrderItem oi = new OrderItem();
            oi.setId(UUID.randomUUID().toString());
            oi.setOrderId(orderId);
            oi.setProductId(product.getId());
            oi.setSkuSnapshot(product.getSku());
            oi.setProductNameSnapshot(product.getName());
            oi.setImageSnapshot(img);
            oi.setLensOption(itemIn.lensOption() != null ? itemIn.lensOption() : "Standard");
            oi.setUnitPriceSnapshot(product.getSalePrice());
            oi.setQuantity(itemIn.quantity());
            oi.setLineTotal(lineTotal);
            preparedItems.add(oi);
        }

        ShippingAddressInput addr = req.shippingAddress();
        ShippingService.ShippingQuote quote = shippingService.calculateQuote(
                addr.provinceCode(), addr.province(), addr.latitude(), addr.longitude(), subtotal, addr.manualFallback());

        BigDecimal computedTotal = subtotal.add(quote.shippingFee());
        if (req.expectedTotalAmount() != null && req.expectedTotalAmount().compareTo(computedTotal) != 0) {
            throw new BusinessException(HttpStatus.CONFLICT, ErrorCode.PRICE_CHANGED,
                    "Tổng tiền đơn hàng (" + req.expectedTotalAmount().toPlainString()
                            + ") không khớp với dữ liệu tính toán chuẩn của hệ thống ("
                            + computedTotal.toPlainString() + " VND).",
                    Map.of("serverTotalAmount", computedTotal, "serverShippingFee", quote.shippingFee()));
        }

        Order order = new Order();
        order.setId(orderId);
        order.setOrderCode(orderCode);
        order.setUserId(userId);
        order.setIdempotencyKey(idempotencyKey);
        order.setOrderStatus(OrderStatus.PENDING_APPROVAL);
        order.setPaymentStatus(PaymentStatus.UNPAID);
        order.setIntendedPaymentMethod(method);
        order.setSubtotalAmount(subtotal);
        order.setShippingFee(quote.shippingFee());
        order.setShippingDiscount(quote.shippingDiscount());
        order.setTotalAmount(computedTotal);
        order.setCurrency("VND");
        order.setReservationExpiresAt(earliestExpiry != null ? earliestExpiry : Instant.now().plusSeconds(1800));
        orderRepository.save(order);
        orderItemRepository.saveAll(preparedItems);

        ShippingAddressSnapshot snap = new ShippingAddressSnapshot();
        snap.setId(UUID.randomUUID().toString());
        snap.setOrderId(orderId);
        snap.setRecipientName(addr.recipientName());
        snap.setRecipientPhone(addr.recipientPhone());
        snap.setRecipientEmail(addr.recipientEmail());
        snap.setCountry(addr.country() != null && !addr.country().isBlank() ? addr.country() : "Vietnam");
        snap.setProvinceCode(addr.provinceCode());
        snap.setProvince(addr.province());
        snap.setDistrict(addr.district() != null ? addr.district() : "");
        snap.setWardCode(addr.wardCode());
        snap.setWard(addr.ward());
        snap.setStreetAddress(addr.streetAddress());
        if (addr.latitude() != null) snap.setLatitude(BigDecimal.valueOf(addr.latitude()));
        if (addr.longitude() != null) snap.setLongitude(BigDecimal.valueOf(addr.longitude()));
        snap.setDeliveryNote(addr.deliveryNote());
        snap.setManualFallback(addr.manualFallback());
        addressSnapshotRepository.save(snap);

        Shipment shipment = new Shipment();
        shipment.setId(UUID.randomUUID().toString());
        shipment.setOrderId(orderId);
        shipment.setDistanceKm(quote.distanceKm());
        shipment.setCalculationMode(quote.calculationMode());
        shipment.setOriginalShippingFee(quote.originalShippingFee());
        shipment.setShippingDiscount(quote.shippingDiscount());
        shipment.setShippingFee(quote.shippingFee());
        shipment.setWarehouseLat(BigDecimal.valueOf(quote.warehouseLat()));
        shipment.setWarehouseLng(BigDecimal.valueOf(quote.warehouseLng()));
        shipment.setShipmentStatus("AWAITING_APPROVAL");
        shipmentRepository.save(shipment);

        recordOrderHistory(orderId, null, OrderStatus.PENDING_APPROVAL, userId, "CUSTOMER",
                "Đơn hàng mới tạo và đã giữ chỗ tồn kho");

        if (req.clearCartAfterOrder()) {
            cartService.clearPurchasedProducts(userId,
                    preparedItems.stream().map(OrderItem::getProductId).toList());
        }

        notificationService.send(userId, "Đặt đơn thành công",
                "Đơn hàng " + orderCode + " đã được tạo và đang chờ người bán xét duyệt.", "ORDER_CREATED", orderId);
        order.setItems(preparedItems);
        order.setShippingAddress(snap);
        order.setShipment(shipment);
        order.setPayments(Collections.emptyList());
        return order;
    }

    @Transactional
    public Order approveOrder(String orderId, String actorId, String actorRole) {
        Order order = getOrderForUpdateOrThrow(orderId);
        stateMachine.assertTransition(order.getOrderStatus(), OrderStatus.APPROVED_AWAITING_PAYMENT);

        if (order.getReservationExpiresAt().isBefore(Instant.now())) {
            expireSingleOrder(order, actorId);
            throw new BusinessException(HttpStatus.CONFLICT, ErrorCode.RESERVATION_EXPIRED,
                    "Thời hạn giữ chỗ tồn kho của đơn hàng đã hết. Đơn hàng đã chuyển sang EXPIRED và giải phóng kho.");
        }

        List<InventoryReservation> active = reservationRepository.findByOrderIdAndStatus(orderId, ReservationStatus.ACTIVE);
        if (active.isEmpty()) {
            throw new BusinessException(HttpStatus.CONFLICT, ErrorCode.RESERVATION_EXPIRED,
                    "Không còn bản ghi giữ chỗ hợp lệ cho đơn hàng này.");
        }

        String actorName = userRepository.findById(actorId).map(User::getFullName).orElse(actorId);
        Instant now = Instant.now();

        order.setOrderStatus(OrderStatus.APPROVED_AWAITING_PAYMENT);
        order.setApprovedBy(actorId);
        order.setApprovedByName(actorName);
        order.setApprovedAt(now);
        order.setUpdatedAt(now);
        orderRepository.save(order);

        recordOrderHistory(orderId, OrderStatus.PENDING_APPROVAL, OrderStatus.APPROVED_AWAITING_PAYMENT,
                actorId, actorRole, "Người bán " + actorName + " đã duyệt đơn, chờ khách hàng thanh toán");
        auditService.log(actorId, actorRole, "APPROVE_ORDER", "ORDER", orderId,
                OrderStatus.PENDING_APPROVAL.name(), OrderStatus.APPROVED_AWAITING_PAYMENT.name(), "Duyệt đơn hàng");
        notificationService.send(order.getUserId(), "Đơn hàng đã được duyệt",
                "Đơn hàng " + order.getOrderCode() + " đã được duyệt. Bạn có thể tiến hành thanh toán ngay.",
                "ORDER_APPROVED", orderId);
        return enrichOrder(order);
    }

    @Transactional
    public Order rejectOrder(String orderId, String reason, String actorId, String actorRole) {
        if (reason == null || reason.trim().length() < 3) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                    "Bắt buộc nhập lý do khi từ chối đơn hàng.");
        }
        Order order = getOrderForUpdateOrThrow(orderId);
        OrderStatus from = order.getOrderStatus();
        stateMachine.assertTransition(from, OrderStatus.REJECTED);

        inventoryService.releaseReservations(orderId, ReservationStatus.RELEASED,
                "Giải phóng kho do Seller từ chối đơn: " + reason.trim(), actorId);

        order.setOrderStatus(OrderStatus.REJECTED);
        order.setRejectionReason(reason.trim());
        order.setRejectedBy(actorId);
        order.setUpdatedAt(Instant.now());
        orderRepository.save(order);

        recordOrderHistory(orderId, from, OrderStatus.REJECTED, actorId, actorRole, reason.trim());
        auditService.log(actorId, actorRole, "REJECT_ORDER", "ORDER", orderId,
                from.name(), OrderStatus.REJECTED.name(), reason.trim());
        notificationService.send(order.getUserId(), "Đơn hàng bị từ chối",
                "Đơn hàng " + order.getOrderCode() + " đã bị từ chối. Lý do: " + reason.trim(),
                "ORDER_REJECTED", orderId);
        return enrichOrder(order);
    }

    @Transactional
    public Order cancelOrder(String orderId, String userId, String reason) {
        Order order = getOrderForUpdateOrThrow(orderId);
        if (!order.getUserId().equals(userId)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN,
                    "Bạn không có quyền hủy đơn hàng của người khác.");
        }
        OrderStatus from = order.getOrderStatus();
        stateMachine.assertTransition(from, OrderStatus.CANCELLED);

        String note = (reason == null || reason.isBlank()) ? "Khách hàng hủy đơn" : reason.trim();
        inventoryService.releaseReservations(orderId, ReservationStatus.RELEASED, note, userId);

        order.setOrderStatus(OrderStatus.CANCELLED);
        order.setUpdatedAt(Instant.now());
        orderRepository.save(order);

        recordOrderHistory(orderId, from, OrderStatus.CANCELLED, userId, "CUSTOMER", note);
        auditService.log(userId, "CUSTOMER", "CANCEL_ORDER", "ORDER", orderId,
                from.name(), OrderStatus.CANCELLED.name(), note);
        return enrichOrder(order);
    }

    @Transactional
    public Order advanceFulfillment(String orderId, OrderStatus targetStatus, String actorId, String actorRole) {
        Order order = getOrderForUpdateOrThrow(orderId);
        OrderStatus from = order.getOrderStatus();
        stateMachine.assertTransition(from, targetStatus);

        if (targetStatus == OrderStatus.DELIVERED) {
            inventoryService.fulfillReservations(orderId, actorId);
        }

        order.setOrderStatus(targetStatus);
        order.setUpdatedAt(Instant.now());
        orderRepository.save(order);

        shipmentRepository.findByOrderId(orderId).ifPresent(ship -> {
            ship.setShipmentStatus(targetStatus.name());
            if (targetStatus == OrderStatus.SHIPPING && ship.getTrackingCode() == null) {
                String suffix = order.getOrderCode().length() > 9
                        ? order.getOrderCode().substring(9)
                        : order.getOrderCode();
                ship.setTrackingCode("VN-EYE-" + suffix);
            }
            ship.setUpdatedAt(Instant.now());
            shipmentRepository.save(ship);

            ShippingStatusHistory ssh = new ShippingStatusHistory();
            ssh.setId(UUID.randomUUID().toString());
            ssh.setShipmentId(ship.getId());
            ssh.setStatus(targetStatus.name());
            ssh.setNote("Cập nhật trạng thái vận chuyển");
            ssh.setActorId(actorId);
            shippingHistoryRepository.save(ssh);
        });

        recordOrderHistory(orderId, from, targetStatus, actorId, actorRole, "Cập nhật xử lý/giao hàng");
        notificationService.send(order.getUserId(), "Cập nhật đơn hàng",
                "Đơn hàng " + order.getOrderCode() + " đã chuyển sang trạng thái " + targetStatus.name() + ".",
                "ORDER_UPDATED", orderId);
        return enrichOrder(order);
    }

    @Scheduled(fixedDelay = 60_000)
    @Transactional
    public void expireStaleOrders() {
        List<Order> expired = orderRepository.findByOrderStatusInAndReservationExpiresAtBefore(
                List.of(OrderStatus.PENDING_APPROVAL, OrderStatus.APPROVED_AWAITING_PAYMENT),
                Instant.now()
        );
        for (Order candidate : expired) {
            orderRepository.findByIdForUpdate(candidate.getId()).ifPresent(locked -> {
                if ((locked.getOrderStatus() == OrderStatus.PENDING_APPROVAL
                        || locked.getOrderStatus() == OrderStatus.APPROVED_AWAITING_PAYMENT)
                        && locked.getReservationExpiresAt().isBefore(Instant.now())) {
                    expireSingleOrder(locked, "SYSTEM_SCHEDULER");
                }
            });
        }
    }

    private void expireSingleOrder(Order order, String actorId) {
        OrderStatus from = order.getOrderStatus();
        inventoryService.releaseReservations(order.getId(), ReservationStatus.EXPIRED,
                "Hết thời hạn giữ chỗ tồn kho", actorId);
        order.setOrderStatus(OrderStatus.EXPIRED);
        order.setUpdatedAt(Instant.now());
        orderRepository.save(order);
        recordOrderHistory(order.getId(), from, OrderStatus.EXPIRED, actorId, "SYSTEM",
                "Đơn hàng hết hạn giữ chỗ");
    }

    public List<Order> listForUser(String userId) {
        return enrichOrders(orderRepository.findByUserIdOrderByCreatedAtDesc(userId));
    }

    public List<Order> listAll() {
        return enrichOrders(orderRepository.findAllByOrderByCreatedAtDesc());
    }

    public Order getOrderOrThrow(String orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND,
                        "Không tìm thấy đơn hàng."));
        return enrichOrder(order);
    }

    public Order getOrderForUpdateOrThrow(String orderId) {
        return orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND,
                        "Không tìm thấy đơn hàng."));
    }

    private List<Order> enrichOrders(List<Order> orders) {
        for (Order o : orders) {
            enrichOrder(o);
        }
        return orders;
    }

    public Order enrichOrder(Order order) {
        if (order == null) return null;
        order.setItems(orderItemRepository.findByOrderId(order.getId()));
        order.setShippingAddress(addressSnapshotRepository.findByOrderId(order.getId()).orElse(null));
        order.setShipment(shipmentRepository.findByOrderId(order.getId()).orElse(null));
        order.setPayments(paymentRepository.findByOrderIdOrderByCreatedAtDesc(order.getId()));
        if (order.getApprovedBy() != null && (order.getApprovedByName() == null || order.getApprovedByName().isBlank())) {
            userRepository.findById(order.getApprovedBy()).ifPresent(u -> order.setApprovedByName(u.getFullName()));
        }
        return order;
    }

    public List<OrderStatusHistory> getHistory(String orderId) {
        return historyRepository.findByOrderIdOrderByCreatedAtAsc(orderId);
    }

    public void recordOrderHistory(String orderId, OrderStatus from, OrderStatus to,
                                   String actorId, String actorRole, String note) {
        OrderStatusHistory h = new OrderStatusHistory();
        h.setId(UUID.randomUUID().toString());
        h.setOrderId(orderId);
        h.setFromStatus(from != null ? from.name() : null);
        h.setToStatus(to.name());
        h.setActorId(actorId);
        h.setActorRole(actorRole);
        h.setNote(note);
        historyRepository.save(h);
    }
}
