package com.eyestore.favorite;

import com.eyestore.common.BusinessException;
import com.eyestore.common.ErrorCode;
import com.eyestore.product.Product;
import com.eyestore.product.ProductRepository;
import com.eyestore.product.ProductService;
import com.eyestore.product.dto.ProductDtos.ProductView;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class FavoriteService {
    private final FavoriteRepository favoriteRepository;
    private final ProductRepository productRepository;
    private final ProductService productService;

    public FavoriteService(
            FavoriteRepository favoriteRepository,
            ProductRepository productRepository,
            ProductService productService
    ) {
        this.favoriteRepository = favoriteRepository;
        this.productRepository = productRepository;
        this.productService = productService;
    }

    public List<ProductView> listForUser(String userId) {
        List<Favorite> favs = favoriteRepository.findByUserIdOrderByCreatedAtDesc(userId);
        List<ProductView> views = new ArrayList<>();
        for (Favorite fav : favs) {
            productRepository.findById(fav.getProductId())
                    .filter(p -> !p.isDeleted())
                    .ifPresent(p -> views.add(productService.getProductDetail(p.getId(), false)));
        }
        return views;
    }

    @Transactional
    public List<ProductView> addFavorite(String userId, String productId) {
        Product product = productRepository.findById(productId)
                .filter(p -> !p.isDeleted())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND,
                        "Không tìm thấy sản phẩm để thêm vào yêu thích."));

        if (!favoriteRepository.existsByUserIdAndProductId(userId, product.getId())) {
            Favorite f = new Favorite();
            f.setId(UUID.randomUUID().toString());
            f.setUserId(userId);
            f.setProductId(product.getId());
            f.setCreatedAt(Instant.now());
            favoriteRepository.save(f);
        }
        return listForUser(userId);
    }

    @Transactional
    public List<ProductView> removeFavorite(String userId, String productId) {
        favoriteRepository.deleteByUserIdAndProductId(userId, productId);
        return listForUser(userId);
    }
}
