package com.eyestore.shipping;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface ShippingAddressSnapshotRepository extends JpaRepository<ShippingAddressSnapshot, String> {
    Optional<ShippingAddressSnapshot> findByOrderId(String orderId);
}
