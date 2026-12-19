package com.eyestore.order;

public enum OrderStatus {
    PENDING_APPROVAL,
    APPROVED_AWAITING_PAYMENT,
    PAYMENT_PROCESSING,
    PAID,
    PROCESSING,
    SHIPPING,
    DELIVERED,
    REJECTED,
    CANCELLED,
    EXPIRED
}
