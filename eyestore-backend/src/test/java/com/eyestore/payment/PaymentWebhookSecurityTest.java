package com.eyestore.payment;

import com.eyestore.common.BusinessException;
import com.eyestore.config.AppProperties;
import com.eyestore.order.Order;
import com.eyestore.order.OrderService;
import com.eyestore.order.OrderStatus;
import com.eyestore.order.dto.OrderDtos.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class PaymentWebhookSecurityTest {

    @Autowired
    private OrderService orderService;
    @Autowired
    private PaymentService paymentService;
    @Autowired
    private AppProperties properties;

    @Test
    void rejectsClientForgedPaidStatusInvalidWebhookAndDeduplicatesReplay() {
        Order order = orderService.createOrder(
                "user_customer_default",
                new CreateOrderRequest(
                        List.of(new OrderItemInput("P003", 1, "Standard", null)),
                        new ShippingAddressInput(
                                "Lê Hoàng Nam", "0901000003", "customer@eyestore.local",
                                "Vietnam", "TP. Hồ Chí Minh", "Quận 1", "Bến Nghé",
                                "42 Lê Lợi", 10.7756, 106.7004, null, false
                        ),
                        "VISA_SANDBOX",
                        "idem_pay_sec_1",
                        false
                ),
                null
        );
        orderService.approveOrder(order.getId(), "user_seller_default", "SELLER");

        // PAY-07: Client-forged PAID status must be rejected
        assertThrows(BusinessException.class, () -> paymentService.createPayment(
                "user_customer_default", order.getId(), "VISA_SANDBOX", "TIMEOUT", "PAID", "pay_forge_1"));

        // PAY-04: Timeout stays PENDING
        Payment pending = paymentService.createPayment(
                "user_customer_default", order.getId(), "VISA_SANDBOX", "TIMEOUT", null, "pay_timeout_1");
        assertEquals(PaymentStatus.PENDING, pending.getStatus());

        String eventId = "evt_sec_test_1";
        String payload = "{\"eventId\":\"" + eventId + "\",\"paymentId\":\"" + pending.getId()
                + "\",\"status\":\"PAID\",\"providerTransactionId\":\"" + pending.getProviderTransactionId() + "\"}";

        // PAY-05: Bad webhook signature must be rejected
        assertThrows(BusinessException.class, () -> paymentService.handleWebhook(
                "VISA_SANDBOX", "invalid-signature", payload, eventId,
                pending.getId(), "PAID", pending.getProviderTransactionId()));

        // PAY-02 + PAY-06: Valid webhook succeeds once, duplicate replay is idempotent
        String validSig = PaymentService.computeHmacHex(payload, properties.getPayment().getWebhookHmacSecret());
        Map<String, Object> first = paymentService.handleWebhook(
                "VISA_SANDBOX", validSig, payload, eventId,
                pending.getId(), "PAID", pending.getProviderTransactionId());
        assertEquals(false, first.get("idempotent"));

        Map<String, Object> replay = paymentService.handleWebhook(
                "VISA_SANDBOX", validSig, payload, eventId,
                pending.getId(), "PAID", pending.getProviderTransactionId());
        assertEquals(true, replay.get("idempotent"));
        assertEquals(OrderStatus.PAID, orderService.getOrderOrThrow(order.getId()).getOrderStatus());
    }
}
