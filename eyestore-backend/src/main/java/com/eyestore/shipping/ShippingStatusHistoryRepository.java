package com.eyestore.shipping;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ShippingStatusHistoryRepository extends JpaRepository<ShippingStatusHistory, String> {
    List<ShippingStatusHistory> findByShipmentIdOrderByCreatedAtAsc(String shipmentId);
}
