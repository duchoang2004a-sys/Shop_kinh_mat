package com.eyestore.payment;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, String> {
    Optional<Payment> findByIdempotencyKey(String idempotencyKey);
    Optional<Payment> findByProviderTransactionId(String providerTransactionId);
    Optional<Payment> findByQrReference(String qrReference);
    List<Payment> findByOrderIdOrderByCreatedAtDesc(String orderId);
    List<Payment> findByOrderIdInOrderByCreatedAtDesc(List<String> orderIds);
    List<Payment> findAllByOrderByCreatedAtDesc();
    List<Payment> findByReviewRequiredTrueOrderByUpdatedAtDesc();
}
