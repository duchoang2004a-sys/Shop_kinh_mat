package com.eyestore.cart;

import com.eyestore.common.ApiResponse;
import com.eyestore.security.UserPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/cart")
@PreAuthorize("isAuthenticated()")
public class CartController {
    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @GetMapping
    public ApiResponse<CartService.CartView> getCart(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(cartService.getCart(principal.getUserId()));
    }

    @PostMapping("/items")
    public ApiResponse<CartService.CartView> addItem(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestBody Map<String, Object> body
    ) {
        String productId = String.valueOf(body.get("productId"));
        int quantity = ((Number) body.get("quantity")).intValue();
        String lensOption = body.get("lensOption") != null ? String.valueOf(body.get("lensOption")) : "Standard";
        return ApiResponse.ok(cartService.addItem(principal.getUserId(), productId, quantity, lensOption));
    }

    @PatchMapping("/items/{id}")
    public ApiResponse<CartService.CartView> updateQty(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String id,
            @RequestBody Map<String, Object> body
    ) {
        int quantity = ((Number) body.get("quantity")).intValue();
        return ApiResponse.ok(cartService.updateItemQuantity(principal.getUserId(), id, quantity));
    }

    @DeleteMapping("/items/{id}")
    public ApiResponse<CartService.CartView> removeItem(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String id
    ) {
        return ApiResponse.ok(cartService.removeItem(principal.getUserId(), id));
    }
}
