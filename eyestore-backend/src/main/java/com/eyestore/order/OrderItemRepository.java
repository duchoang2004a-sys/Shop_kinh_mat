package com.eyestore.order;

import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderItemRepository extends JpaRepository<OrderItem, String> {
    java.util.List<OrderItem> findByOrderId(String orderId);
}
