package com.eyestore.favorite;

import com.eyestore.common.ApiResponse;
import com.eyestore.product.dto.ProductDtos.ProductView;
import com.eyestore.security.UserPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/favorites")
@PreAuthorize("isAuthenticated()")
public class FavoriteController {
    private final FavoriteService favoriteService;

    public FavoriteController(FavoriteService favoriteService) {
        this.favoriteService = favoriteService;
    }

    @GetMapping
    public ApiResponse<List<ProductView>> list(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(favoriteService.listForUser(principal.getUserId()));
    }

    @PostMapping("/{productId}")
    public ApiResponse<List<ProductView>> add(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String productId
    ) {
        return ApiResponse.ok(favoriteService.addFavorite(principal.getUserId(), productId));
    }

    @DeleteMapping("/{productId}")
    public ApiResponse<List<ProductView>> remove(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String productId
    ) {
        return ApiResponse.ok(favoriteService.removeFavorite(principal.getUserId(), productId));
    }
}
