package com.eyestore.payment;

import com.eyestore.audit.AuditLogRepository;
import com.eyestore.auth.AuthService;
import com.eyestore.auth.dto.AuthDtos.LoginRequest;
import com.eyestore.common.BusinessException;
import com.eyestore.common.ErrorCode;
import com.eyestore.config.AppProperties;
import com.eyestore.order.Order;
import com.eyestore.order.OrderService;
import com.eyestore.order.OrderStatus;
import com.eyestore.order.dto.OrderDtos.CreateOrderRequest;
import com.eyestore.order.dto.OrderDtos.OrderItemInput;
import com.eyestore.order.dto.OrderDtos.ShippingAddressInput;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class VietQrAndPaymentFlowIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private AuthService authService;
    @Autowired private OrderService orderService;
    @Autowired private PaymentService paymentService;
    @Autowired private PaymentRepository paymentRepository;
    @Autowired private VietQrService vietQrService;
    @Autowired private AuditLogRepository auditLogRepository;
    @Autowired private AppProperties properties;

    private Order createApprovedOrder(String method, String key) {
        Order order = orderService.createOrder(
                "user_customer_default",
                new CreateOrderRequest(
                        List.of(new OrderItemInput("P003", 1, "Standard", null)),
                        new ShippingAddressInput(
                                "Lê Hoàng Nam", "0901000003", "customer@eyestore.local",
                                "Vietnam", "TP. Hồ Chí Minh", "", "Phường Bến Nghé",
                                "42 Lê Lợi", 10.7798, 106.7019, null, false, "79", "79_01"
                        ),
                        method,
                        key,
                        false
                ),
                null
        );
        return orderService.approveOrder(order.getId(), "user_seller_default", "SELLER");
    }

    @Test
    void enforcesBankConfigRbacAndGeneratesValidEmvCoVietQr() throws Exception {
        String customerToken = authService.login(
                new LoginRequest("customer@eyestore.local", "Customer@123456")).accessToken();
        String sellerToken = authService.login(
                new LoginRequest("seller@eyestore.local", "Seller@123456")).accessToken();
        String adminToken = authService.login(
                new LoginRequest("admin@eyestore.local", "Admin@123456")).accessToken();

        String updateBody = """
                {
                  "bankBin": "970436",
                  "bankName": "Vietcombank",
                  "accountNumber": "9998887776",
                  "accountName": "CONG TY EYESTORE VN",
                  "qrTtlMinutes": 15,
                  "providerMode": "MANUAL_VERIFICATION"
                }
                """;

        // TC-QR-14: Only SUPER_ADMIN can configure bank account
        mockMvc.perform(put("/api/admin/bank-config")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/admin/bank-config")
                        .header("Authorization", "Bearer " + sellerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/admin/bank-config")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accountNumber").value("9998887776"));

        Order approved = createApprovedOrder("BANK_TRANSFER_QR", "qr_gen_order_1");
        assertNotNull(approved.getApprovedByName());
        assertNotNull(approved.getApprovedAt());

        // TC-QR-02..05: Create VietQR payment -> PENDING + EMVCo payload + CRC16 valid
        Payment qrPayment = paymentService.createPayment(
                "user_customer_default", approved.getId(), "BANK_TRANSFER_QR", null, null, "qr_idem_1");
        assertEquals(PaymentStatus.PENDING, qrPayment.getStatus());
        assertEquals("9998887776", qrPayment.getBankAccountNumber());
        assertNotNull(qrPayment.getQrPayload());
        assertNotNull(qrPayment.getQrReference());
        assertTrue(qrPayment.getQrExpiresAt().isAfter(Instant.now()));
        assertTrue(VietQrService.verifyCrc16(qrPayment.getQrPayload()));
        String vndStr = approved.getTotalAmount().setScale(0, RoundingMode.HALF_UP).toPlainString();
        assertTrue(qrPayment.getQrPayload().contains("5303704"));
        assertTrue(qrPayment.getQrPayload().contains("54" + String.format("%02d", vndStr.length()) + vndStr));

        // TC-QR-06 & TC-QR-07: Opening/Reconciling VietQR NEVER auto-marks PAID
        Payment polled = paymentService.reconcilePendingPayment(qrPayment.getId(), "user_customer_default");
        assertEquals(PaymentStatus.PENDING, polled.getStatus());
        assertEquals(OrderStatus.APPROVED_AWAITING_PAYMENT, orderService.getOrderOrThrow(approved.getId()).getOrderStatus());

        // TC-QR-12: QR regeneration replaces old pending QR payload cleanly
        Payment regenerated = paymentService.createPayment(
                "user_customer_default", approved.getId(), "BANK_TRANSFER_QR",
                null, null, approved.getTotalAmount(), true, "qr_regen_1");
        assertEquals(PaymentStatus.PENDING, regenerated.getStatus());
        assertNotEquals(qrPayment.getId(), regenerated.getId());
        assertEquals(PaymentStatus.FAILED, paymentRepository.findById(qrPayment.getId()).orElseThrow().getStatus());
    }

    @Test
    void enforcesWebhookValidationUnderpayOverpayAndManualSellerConfirmation() throws Exception {
        Order oWebhook = createApprovedOrder("BANK_TRANSFER_QR", "qr_webhook_order");
        Payment qr = paymentService.createPayment(
                "user_customer_default", oWebhook.getId(), "BANK_TRANSFER_QR", null, null, "qr_wh_pay_1");
        String secret = properties.getPayment().getWebhookHmacSecret();

        // TC-QR-09: Underpayment flags anomaly & keeps PENDING (never marks PAID)
        String underPayload = "{\"eventId\":\"evt_under_1\",\"paymentId\":\"" + qr.getId()
                + "\",\"status\":\"PAID\",\"providerTransactionId\":\"FT_UNDER\",\"paidAmount\":10000"
                + ",\"orderReference\":\"" + qr.getQrReference() + "\",\"receivingAccount\":\"" + qr.getBankAccountNumber() + "\"}";
        String underSig = PaymentService.computeHmacHex(underPayload, secret);
        Map<String, Object> underRes = paymentService.handleWebhook(
                "BANK_TRANSFER_QR", underSig, underPayload, "evt_under_1", qr.getId(), "PAID", "FT_UNDER",
                BigDecimal.valueOf(10_000), qr.getQrReference(), qr.getBankAccountNumber());
        assertEquals(true, underRes.get("reviewRequired"));
        assertEquals("UNDERPAID", underRes.get("anomaly"));
        Payment underFlagged = paymentRepository.findById(qr.getId()).orElseThrow();
        assertTrue(underFlagged.isReviewRequired());
        assertEquals(PaymentStatus.PENDING, underFlagged.getStatus());

        // TC-QR-10: Overpay flags reviewRequired=true without auto-PAID
        BigDecimal overAmt = qr.getAmount().add(BigDecimal.valueOf(50_000));
        String overPayload = "{\"eventId\":\"evt_over_1\",\"paymentId\":\"" + qr.getId()
                + "\",\"status\":\"PAID\",\"providerTransactionId\":\"FT_OVER\",\"paidAmount\":" + overAmt
                + ",\"orderReference\":\"" + qr.getQrReference() + "\",\"receivingAccount\":\"" + qr.getBankAccountNumber() + "\"}";
        String overSig = PaymentService.computeHmacHex(overPayload, secret);
        Map<String, Object> overRes = paymentService.handleWebhook(
                "BANK_TRANSFER_QR", overSig, overPayload, "evt_over_1", qr.getId(), "PAID", "FT_OVER",
                overAmt, qr.getQrReference(), qr.getBankAccountNumber());
        assertEquals(true, overRes.get("reviewRequired"));
        Payment flagged = paymentRepository.findById(qr.getId()).orElseThrow();
        assertTrue(flagged.isReviewRequired());
        assertEquals(PaymentStatus.PENDING, flagged.getStatus());

        // TC-QR-08: Exact matching webhook marks PAID + Order PAID
        String exactPayload = "{\"eventId\":\"evt_exact_1\",\"paymentId\":\"" + qr.getId()
                + "\",\"status\":\"PAID\",\"providerTransactionId\":\"FT_EXACT_88\",\"paidAmount\":" + qr.getAmount()
                + ",\"orderReference\":\"" + qr.getQrReference() + "\",\"receivingAccount\":\"" + qr.getBankAccountNumber() + "\"}";
        String exactSig = PaymentService.computeHmacHex(exactPayload, secret);
        paymentService.handleWebhook("BANK_TRANSFER_QR", exactSig, exactPayload, "evt_exact_1",
                qr.getId(), "PAID", "FT_EXACT_88", qr.getAmount(), qr.getQrReference(), qr.getBankAccountNumber());
        assertEquals(PaymentStatus.PAID, paymentRepository.findById(qr.getId()).orElseThrow().getStatus());
        assertEquals(OrderStatus.PAID, orderService.getOrderOrThrow(oWebhook.getId()).getOrderStatus());

        // TC-QR-13 & TC-QR-16: Manual confirmation by Seller with bank ref & audit log
        Order oManual = createApprovedOrder("BANK_TRANSFER_QR", "qr_manual_order");
        Payment qrManual = paymentService.createPayment(
                "user_customer_default", oManual.getId(), "BANK_TRANSFER_QR", null, null, "qr_man_pay_1");

        // Reject missing bank ref
        assertThrows(BusinessException.class, () -> paymentService.confirmManualBankTransfer(
                qrManual.getId(), " ", qrManual.getAmount(), "test", "user_seller_default", "SELLER"));
        // Reject wrong verified amount
        assertThrows(BusinessException.class, () -> paymentService.confirmManualBankTransfer(
                qrManual.getId(), "FT2026999", BigDecimal.valueOf(5000), "wrong amt", "user_seller_default", "SELLER"));

        Payment confirmed = paymentService.confirmManualBankTransfer(
                qrManual.getId(), "FT20261206001", qrManual.getAmount(), "Đã kiểm tra sao kê VCB",
                "user_seller_default", "SELLER");
        assertEquals(PaymentStatus.PAID, confirmed.getStatus());
        assertEquals("FT20261206001", confirmed.getBankTransactionRef());
        assertNotNull(confirmed.getConfirmedByName());
        assertEquals(OrderStatus.PAID, orderService.getOrderOrThrow(oManual.getId()).getOrderStatus());
        assertFalse(auditLogRepository.findTop100ByOrderByCreatedAtDesc().isEmpty());

        // TC-QR-11: Expired QR rejected on webhook
        Order oExp = createApprovedOrder("BANK_TRANSFER_QR", "qr_exp_order");
        Payment qrExp = paymentService.createPayment(
                "user_customer_default", oExp.getId(), "BANK_TRANSFER_QR", null, null, "qr_exp_pay_1");
        qrExp.setQrExpiresAt(Instant.now().minusSeconds(60));
        paymentRepository.save(qrExp);

        String expPayload = "{\"eventId\":\"evt_exp_1\",\"paymentId\":\"" + qrExp.getId()
                + "\",\"status\":\"PAID\",\"paidAmount\":" + qrExp.getAmount() + "}";
        String expSig = PaymentService.computeHmacHex(expPayload, secret);
        BusinessException expEx = assertThrows(BusinessException.class, () -> paymentService.handleWebhook(
                "BANK_TRANSFER_QR", expSig, expPayload, "evt_exp_1", qrExp.getId(), "PAID",
                "FT_EXP", qrExp.getAmount(), qrExp.getQrReference(), qrExp.getBankAccountNumber()));
        assertEquals(ErrorCode.QR_EXPIRED, expEx.getErrorCode());

        // TC-PAY-03 & TC-HIS-03: Google Pay Cancel + Amount Tamper + Customer /api/payments/my
        Order oGpay = createApprovedOrder("GOOGLE_PAY_TEST", "gpay_cancel_order");
        assertThrows(BusinessException.class, () -> paymentService.createPayment(
                "user_customer_default", oGpay.getId(), "GOOGLE_PAY_TEST",
                "SUCCESS", null, BigDecimal.valueOf(1_000), false, "gpay_tamper_amt"));

        Payment cancelled = paymentService.createPayment(
                "user_customer_default", oGpay.getId(), "GOOGLE_PAY_TEST", "CANCELLED", null, "gpay_cancel_1");
        assertEquals(PaymentStatus.FAILED, cancelled.getStatus());
        assertTrue(cancelled.getFailureReason().toLowerCase().contains("hủy"));

        String customerToken = authService.login(
                new LoginRequest("customer@eyestore.local", "Customer@123456")).accessToken();
        mockMvc.perform(get("/api/payments/my")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].id").exists());
    }
}
