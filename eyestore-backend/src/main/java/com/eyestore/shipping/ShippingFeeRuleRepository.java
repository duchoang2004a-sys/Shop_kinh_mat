package com.eyestore.shipping;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface ShippingFeeRuleRepository extends JpaRepository<ShippingFeeRule, String> {
    Optional<ShippingFeeRule> findFirstByIsActiveTrue();
}
