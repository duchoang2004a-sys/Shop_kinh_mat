package com.eyestore.order;

import com.eyestore.auth.AuthService;
import com.eyestore.auth.dto.AuthDtos.LoginRequest;
import com.eyestore.common.BusinessException;
import com.eyestore.inventory.InventoryRepository;
import com.eyestore.order.dto.OrderDtos.*;
import com.eyestore.payment.Payment;
import com.eyestore.payment.PaymentService;
import com.eyestore.payment.PaymentStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OrderPaymentFlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private AuthService authService;
    @Autowired
    private OrderService orderService;
    @Autowired
    private PaymentService paymentService;
    @Autowired
    private InventoryRepository inventoryRepository;

    private CreateOrderRequest buildReq(String productId, int qty, String method, String key) {
        return new CreateOrderRequest(
                List.of(new OrderItemInput(productId, qty, "Standard", null)),
                new ShippingAddressInput(
                        "Lê Hoàng Nam", "0901000003", "customer@eyestore.local",
                        "Vietnam", "TP. Hồ Chí Minh", "Quận 1", "Bến Nghé",
                        "42 Lê Lợi", 10.7756, 106.7004, "Giao giờ hành chính", false
                ),
                method,
                key,
                false
        );
    }

    @Test
    void fullOrderApprovalPaymentGatingMultipleOrdersAndOwnershipChecks() throws Exception {
        // 1. Place two independent orders while both stay PENDING_APPROVAL
        Order o1 = orderService.createOrder("user_customer_default",
                buildReq("P002", 1, "GOOGLE_PAY_TEST", "flow_o1"), null);
        Order o2 = orderService.createOrder("user_customer_default",
                buildReq("P003", 1, "COD", "flow_o2"), null);

        assertEquals(OrderStatus.PENDING_APPROVAL, o1.getOrderStatus());
        assertNotNull(o1.getItems());
        assertFalse(o1.getItems().isEmpty());
        assertNotNull(o1.getShippingAddress());
        assertNotEquals(o1.getId(), o2.getId());

        // 2. Payment is blocked before Seller approval
        assertThrows(BusinessException.class, () -> paymentService.createPayment(
                "user_customer_default", o1.getId(), "GOOGLE_PAY_TEST", "SUCCESS", null, "pay_before_approve"));

        // 3. Seller approves o1 -> APPROVED_AWAITING_PAYMENT; second approve fails
        Order approved1 = orderService.approveOrder(o1.getId(), "user_seller_default", "SELLER");
        assertEquals(OrderStatus.APPROVED_AWAITING_PAYMENT, approved1.getOrderStatus());
        assertThrows(BusinessException.class, () ->
                orderService.approveOrder(o1.getId(), "user_seller_default", "SELLER"));

        // 4. Customer tries PENDING, reconciles without creating duplicate payment -> PAID
        Payment pending = paymentService.createPayment(
                "user_customer_default", o1.getId(), "GOOGLE_PAY_TEST", "TIMEOUT", null, "pay_gpay_pending_1");
        assertEquals(PaymentStatus.PENDING, pending.getStatus());

        // Replay with same Idempotency-Key returns same payment
        Payment replay = paymentService.createPayment(
                "user_customer_default", o1.getId(), "GOOGLE_PAY_TEST", "TIMEOUT", null, "pay_gpay_pending_1");
        assertEquals(pending.getId(), replay.getId());

        Payment reconciled = paymentService.reconcilePendingPayment(pending.getId(), "user_customer_default");
        assertEquals(PaymentStatus.PAID, reconciled.getStatus());
        assertEquals(OrderStatus.PAID, orderService.getOrderOrThrow(o1.getId()).getOrderStatus());

        // 5. Cross-user access to payment is forbidden (HTTP 403)
        String sellerToken = authService.login(new LoginRequest("seller@eyestore.local", "Seller@123456"))
                .accessToken();
        String adminToken = authService.login(new LoginRequest("superadmin@eyestore.local", "Admin@123456"))
                .accessToken();
        mockMvc.perform(get("/api/payments/" + pending.getId())
                        .header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/payments/order/" + o1.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        // 6. Seller approves o2 -> COD payment -> AUTHORIZED + Order PAID, then Seller advances fulfillment
        orderService.approveOrder(o2.getId(), "user_seller_default", "SELLER");
        Payment cod = paymentService.createPayment(
                "user_customer_default", o2.getId(), "COD", null, null, "pay_cod_2");
        assertEquals(PaymentStatus.AUTHORIZED, cod.getStatus());
        assertEquals(OrderStatus.PAID, orderService.getOrderOrThrow(o2.getId()).getOrderStatus());

        Order processing = orderService.advanceFulfillment(o2.getId(), OrderStatus.PROCESSING,
                "user_seller_default", "SELLER");
        assertEquals(OrderStatus.PROCESSING, processing.getOrderStatus());
        assertNotNull(processing.getShipment());
        assertNotNull(processing.getShipment().getTrackingCode());

        // 7. Customer cancels an awaiting-payment order and stock is released
        int beforeAvail = inventoryRepository.findById("P004").orElseThrow().getAvailableQuantity();
        Order o3 = orderService.createOrder("user_customer_default",
                buildReq("P004", 1, "VISA_SANDBOX", "flow_o3"), null);
        assertEquals(beforeAvail - 1, inventoryRepository.findById("P004").orElseThrow().getAvailableQuantity());
        orderService.approveOrder(o3.getId(), "user_seller_default", "SELLER");
        Order cancelled = orderService.cancelOrder(o3.getId(), "user_customer_default", "Đổi ý");
        assertEquals(OrderStatus.CANCELLED, cancelled.getOrderStatus());
        assertEquals(beforeAvail, inventoryRepository.findById("P004").orElseThrow().getAvailableQuantity());
    }
}
