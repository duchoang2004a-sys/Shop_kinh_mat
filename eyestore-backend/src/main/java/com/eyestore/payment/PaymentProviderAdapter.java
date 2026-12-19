package com.eyestore.payment;

import com.eyestore.order.Order;

public interface PaymentProviderAdapter {
    PaymentProviderType supports();
    AdapterInitiationResult initiate(Order order, String paymentId, String simulateOutcome);

    record AdapterInitiationResult(
            PaymentStatus initialStatus,
            String providerTransactionId,
            String failureReason,
            boolean triggerVerifiedWebhook
    ) {}
}
