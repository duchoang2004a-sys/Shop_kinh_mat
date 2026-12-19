package com.eyestore.product;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, String> {
    Optional<Product> findBySku(String sku);
    boolean existsBySkuAndIdNot(String sku, String id);
    List<Product> findByIsDeletedFalse();
}
