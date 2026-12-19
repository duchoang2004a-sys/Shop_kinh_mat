package com.eyestore.cart;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface CartItemRepository extends JpaRepository<CartItem, String> {
    List<CartItem> findByCartId(String cartId);
    Optional<CartItem> findByCartIdAndProductIdAndLensOption(String cartId, String productId, String lensOption);
    void deleteByCartIdAndProductId(String cartId, String productId);
}
