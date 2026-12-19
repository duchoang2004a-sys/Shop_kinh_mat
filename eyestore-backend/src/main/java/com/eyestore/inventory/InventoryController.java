package com.eyestore.inventory;

import com.eyestore.common.ApiResponse;
import com.eyestore.common.BusinessException;
import com.eyestore.common.ErrorCode;
import com.eyestore.security.UserPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/inventory")
public class InventoryController {
    private final InventoryRepository inventoryRepository;
    private final InventoryMovementRepository movementRepository;
    private final InventoryService inventoryService;

    public InventoryController(
            InventoryRepository inventoryRepository,
            InventoryMovementRepository movementRepository,
            InventoryService inventoryService
    ) {
        this.inventoryRepository = inventoryRepository;
        this.movementRepository = movementRepository;
        this.inventoryService = inventoryService;
    }

    @GetMapping
    public ApiResponse<List<Inventory>> listAll() {
        return ApiResponse.ok(inventoryRepository.findAll());
    }

    @GetMapping("/{productId}")
    public ApiResponse<Inventory> getByProduct(@PathVariable String productId) {
        Inventory inv = inventoryRepository.findById(productId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND,
                        "Không tìm thấy tồn kho sản phẩm."));
        return ApiResponse.ok(inv);
    }

    @PostMapping("/adjust")
    @PreAuthorize("hasAnyRole('SELLER','SUPER_ADMIN')")
    public ApiResponse<Inventory> adjust(
            @RequestBody Map<String, Object> body,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        String productId = String.valueOf(body.get("productId"));
        int newStock = ((Number) body.get("newStockOnHand")).intValue();
        String reason = body.get("reason") != null ? String.valueOf(body.get("reason")) : "";
        return ApiResponse.ok(inventoryService.adjustStock(
                productId, newStock, reason, actor.getUserId(), String.join(",", actor.getRoles())));
    }

    @GetMapping("/movements")
    @PreAuthorize("hasAnyRole('SELLER','SUPER_ADMIN')")
    public ApiResponse<List<InventoryMovement>> movements() {
        return ApiResponse.ok(movementRepository.findTop100ByOrderByCreatedAtDesc());
    }
}
