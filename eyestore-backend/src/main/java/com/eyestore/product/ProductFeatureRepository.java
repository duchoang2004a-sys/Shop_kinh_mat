package com.eyestore.product;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ProductFeatureRepository extends JpaRepository<ProductFeature, String> {
    List<ProductFeature> findByProductId(String productId);
    void deleteByProductId(String productId);
}
