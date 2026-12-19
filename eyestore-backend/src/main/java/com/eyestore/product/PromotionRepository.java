package com.eyestore.product;

import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.List;

public interface PromotionRepository extends JpaRepository<Promotion, String> {
    List<Promotion> findByIsActiveTrueAndStartsAtBeforeAndEndsAtAfter(Instant now1, Instant now2);
}
