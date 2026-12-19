package com.eyestore.payment;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface PaymentWebhookEventRepository extends JpaRepository<PaymentWebhookEvent, String> {
    boolean existsByEventId(String eventId);
    List<PaymentWebhookEvent> findTop100ByOrderByProcessedAtDesc();
}
