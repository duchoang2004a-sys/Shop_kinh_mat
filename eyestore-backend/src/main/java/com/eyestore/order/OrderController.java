package com.eyestore.order;

import com.eyestore.common.ApiResponse;
import com.eyestore.common.BusinessException;
import com.eyestore.common.ErrorCode;
import com.eyestore.order.dto.OrderDtos.*;
import com.eyestore.security.UserPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
public class OrderController {
    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping("/api/orders")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Order>> create(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody CreateOrderRequest request
    ) {
        Order created = orderService.createOrder(principal.getUserId(), request, idempotencyKey);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(created));
    }

    @GetMapping("/api/orders")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<Order>> list(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) String scope
    ) {
        boolean isStaff = principal.hasRole("SELLER") || principal.hasRole("SUPER_ADMIN");
        if ("all".equalsIgnoreCase(scope) && isStaff) {
            return ApiResponse.ok(orderService.listAll());
        }
        return ApiResponse.ok(orderService.listForUser(principal.getUserId()));
    }

    @GetMapping("/api/orders/{id}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Order> detail(@PathVariable String id, @AuthenticationPrincipal UserPrincipal principal) {
        Order order = orderService.getOrderOrThrow(id);
        boolean isStaff = principal.hasRole("SELLER") || principal.hasRole("SUPER_ADMIN");
        if (!isStaff && !order.getUserId().equals(principal.getUserId())) {
            throw new BusinessException(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN,
                    "Bạn không được phép xem đơn hàng của người dùng khác.");
        }
        return ApiResponse.ok(order);
    }

    @PostMapping("/api/orders/{id}/approve")
    @PreAuthorize("hasAnyRole('SELLER','SUPER_ADMIN')")
    public ApiResponse<Order> approve(@PathVariable String id, @AuthenticationPrincipal UserPrincipal actor) {
        return ApiResponse.ok(orderService.approveOrder(id, actor.getUserId(), String.join(",", actor.getRoles())));
    }

    @PostMapping("/api/orders/{id}/reject")
    @PreAuthorize("hasAnyRole('SELLER','SUPER_ADMIN')")
    public ApiResponse<Order> reject(
            @PathVariable String id,
            @Valid @RequestBody RejectOrderRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ApiResponse.ok(orderService.rejectOrder(id, request.reason(),
                actor.getUserId(), String.join(",", actor.getRoles())));
    }

    @PostMapping("/api/orders/{id}/cancel")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Order> cancel(
            @PathVariable String id,
            @RequestBody(required = false) CancelOrderRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok(orderService.cancelOrder(id, principal.getUserId(),
                request != null ? request.reason() : null));
    }

    @GetMapping("/api/orders/{id}/history")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<OrderStatusHistory>> history(
            @PathVariable String id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        Order order = orderService.getOrderOrThrow(id);
        boolean isStaff = principal.hasRole("SELLER") || principal.hasRole("SUPER_ADMIN");
        if (!isStaff && !order.getUserId().equals(principal.getUserId())) {
            throw new BusinessException(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN, "Không có quyền truy cập.");
        }
        return ApiResponse.ok(orderService.getHistory(id));
    }

    @PatchMapping("/api/shipping/{orderId}/status")
    @PreAuthorize("hasAnyRole('SELLER','SUPER_ADMIN')")
    public ApiResponse<Order> advanceShipping(
            @PathVariable String orderId,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        OrderStatus target = OrderStatus.valueOf(body.get("status").trim().toUpperCase());
        return ApiResponse.ok(orderService.advanceFulfillment(orderId, target,
                actor.getUserId(), String.join(",", actor.getRoles())));
    }
}
