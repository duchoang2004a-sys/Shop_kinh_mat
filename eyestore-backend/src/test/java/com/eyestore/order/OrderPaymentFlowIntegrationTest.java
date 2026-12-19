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
                        "Lê Hoàng Nam",
                        "0901000003",
                        "customer@eyestore.local",
                        "Vietnam",
                        "TP. Hồ Chí Minh",
                        "Quận 1",
                        "Bến Nghé",
                        "42 Lê Lợi",
                        10.7756,
                        106.7004,
                        "Giao giờ hành chính",
                        false
                ),
                method,
                key,
                false
        );
    }

    @Test
    void fullOrderApprovalPaymentGatingMultipleOrdersAndStaffVisibility() throws Exception {
        // 1. Customer may create multiple independent orders.
        Order o1 = orderService.createOrder(
                "user_customer_default",
                buildReq("P002", 1, "GOOGLE_PAY_TEST", "flow_o1"),
                null
        );
        Order o2 = orderService.createOrder(
                "user_customer_default",
                buildReq("P003", 1, "COD", "flow_o2"),
                null
        );

        assertEquals(OrderStatus.PENDING_APPROVAL, o1.getOrderStatus());
        assertEquals(OrderStatus.PENDING_APPROVAL, o2.getOrderStatus());
        assertNotNull(o1.getItems());
        assertFalse(o1.getItems().isEmpty());
        assertNotNull(o1.getShippingAddress());
        assertNotEquals(o1.getId(), o2.getId());

        // 2. Payment must be rejected while the order is waiting for Seller approval.
        assertThrows(BusinessException.class, () -> paymentService.createPayment(
                "user_customer_default",
                o1.getId(),
                "GOOGLE_PAY_TEST",
                "SUCCESS",
                null,
                "pay_before_approve"
        ));

        // 3. Seller approves the first order. Duplicate approval must be rejected.
        Order approved1 = orderService.approveOrder(
                o1.getId(), "user_seller_default", "SELLER"
        );
        assertEquals(OrderStatus.APPROVED_AWAITING_PAYMENT, approved1.getOrderStatus());
        assertThrows(BusinessException.class, () -> orderService.approveOrder(
                o1.getId(), "user_seller_default", "SELLER"
        ));

        // 4. Google Pay TEST returns PENDING for TIMEOUT; reconciliation uses the
        // actual PaymentService method and does not create a second payment.
        Payment pending = paymentService.createPayment(
                "user_customer_default",
                o1.getId(),
                "GOOGLE_PAY_TEST",
                "TIMEOUT",
                null,
                "pay_gpay_pending_1"
        );
        assertEquals(PaymentStatus.PENDING, pending.getStatus());

        Payment replay = paymentService.createPayment(
                "user_customer_default",
                o1.getId(),
                "GOOGLE_PAY_TEST",
                "TIMEOUT",
                null,
                "pay_gpay_pending_1"
        );
        assertEquals(pending.getId(), replay.getId());

        Payment reconciled = paymentService.reconcilePendingPayment(
                pending.getId(), "user_customer_default"
        );
        assertEquals(PaymentStatus.PAID, reconciled.getStatus());
        assertEquals(OrderStatus.PAID, orderService.getOrderOrThrow(o1.getId()).getOrderStatus());

        // A non-owner customer identity must not be allowed to read this payment.
        assertThrows(BusinessException.class, () -> paymentService.getPaymentForViewer(
                pending.getId(), "user_other_customer", false
        ));

        // Seller and Super Admin are staff and may inspect payment details.
        String sellerToken = authService.login(
                new LoginRequest("seller@eyestore.local", "Seller@123456")
        ).accessToken();
        String adminToken = authService.login(
                new LoginRequest("admin@eyestore.local", "Admin@123456")
        ).accessToken();

        mockMvc.perform(get("/api/payments/" + pending.getId())
                        .header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/payments/order/" + o1.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        // 5. COD authorization moves the order directly to PROCESSING and can advance to SHIPPING -> DELIVERED.
        orderService.approveOrder(o2.getId(), "user_seller_default", "SELLER");
        Payment cod = paymentService.createPayment(
                "user_customer_default",
                o2.getId(),
                "COD",
                null,
                null,
                "pay_cod_2"
        );
        assertEquals(PaymentStatus.AUTHORIZED, cod.getStatus());

        Order o2AfterCod = orderService.getOrderOrThrow(o2.getId());
        assertEquals(OrderStatus.PROCESSING, o2AfterCod.getOrderStatus());
        assertEquals(PaymentStatus.AUTHORIZED, o2AfterCod.getPaymentStatus());

        Order shipped2 = orderService.advanceFulfillment(
                o2.getId(), OrderStatus.SHIPPING, "user_seller_default", "SELLER"
        );
        assertEquals(OrderStatus.SHIPPING, shipped2.getOrderStatus());
        assertNotNull(shipped2.getShipment());
        assertNotNull(shipped2.getShipment().getTrackingCode());

        Order delivered2 = orderService.advanceFulfillment(
                o2.getId(), OrderStatus.DELIVERED, "user_seller_default", "SELLER"
        );
        assertEquals(OrderStatus.DELIVERED, delivered2.getOrderStatus());

        // 6. Customer cancellation before payment releases reserved inventory cleanly.
        int beforeP004 = inventoryRepository.findById("P004").orElseThrow().getAvailableQuantity();
        Order o3 = orderService.createOrder(
                "user_customer_default",
                buildReq("P004", 2, "GOOGLE_PAY_TEST", "flow_o3_cancel"),
                null
        );
        assertEquals(beforeP004 - 2, inventoryRepository.findById("P004").orElseThrow().getAvailableQuantity());

        Order cancelled3 = orderService.cancelOrder(o3.getId(), "user_customer_default", "Đổi ý trước khi thanh toán");
        assertEquals(OrderStatus.CANCELLED, cancelled3.getOrderStatus());
        assertEquals(beforeP004, inventoryRepository.findById("P004").orElseThrow().getAvailableQuantity());
    }
}