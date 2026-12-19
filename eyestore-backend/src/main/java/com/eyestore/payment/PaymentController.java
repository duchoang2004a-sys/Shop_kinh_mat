package com.eyestore.payment;

import com.eyestore.common.ApiResponse;
import com.eyestore.security.UserPrincipal;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {
    private final PaymentService paymentService;
    private final ObjectMapper objectMapper;

    public PaymentController(PaymentService paymentService, ObjectMapper objectMapper) {
        this.paymentService = paymentService;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/config")
    public ApiResponse<Map<String, Object>> config() {
        return ApiResponse.ok(paymentService.getPublicPaymentConfig());
    }

    @PostMapping("/create")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Payment>> create(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestBody Map<String, Object> body
    ) {
        String orderId = body.get("orderId") != null ? String.valueOf(body.get("orderId")) : null;
        String provider = body.get("provider") != null ? String.valueOf(body.get("provider")) : null;
        String simulateOutcome = body.get("simulateOutcome") != null ? String.valueOf(body.get("simulateOutcome")) : null;
        String status = body.get("status") != null ? String.valueOf(body.get("status")) : null;
        BigDecimal expectedAmount = parseBigDecimal(body.get("expectedAmount"));
        boolean regenerateQr = Boolean.TRUE.equals(body.get("regenerateQr"));

        Payment payment = paymentService.createPayment(
                principal.getUserId(),
                orderId,
                provider,
                simulateOutcome,
                status,
                expectedAmount,
                regenerateQr,
                idempotencyKey
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(payment));
    }

    @GetMapping("/my")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<Payment>> listMyPayments(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(paymentService.listPaymentsForUser(principal.getUserId()));
    }

    @GetMapping("/order/{orderId}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<Payment>> listByOrder(
            @PathVariable String orderId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        boolean isStaff = principal.hasRole("SELLER") || principal.hasRole("SUPER_ADMIN");
        return ApiResponse.ok(paymentService.listPaymentsForOrder(orderId, principal.getUserId(), isStaff));
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Payment> getPayment(
            @PathVariable String id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        boolean isStaff = principal.hasRole("SELLER") || principal.hasRole("SUPER_ADMIN");
        return ApiResponse.ok(paymentService.getPaymentForViewer(id, principal.getUserId(), isStaff));
    }

    @PostMapping("/webhook/{provider}")
    public ApiResponse<Map<String, Object>> webhook(
            @PathVariable String provider,
            @RequestHeader(value = "X-EyeStore-Signature", required = false) String signature,
            @RequestBody String rawPayload
    ) throws Exception {
        JsonNode json = objectMapper.readTree(rawPayload);
        BigDecimal paidAmount = json.hasNonNull("paidAmount") ? json.path("paidAmount").decimalValue()
                : (json.hasNonNull("amount") ? json.path("amount").decimalValue() : null);
        String orderReference = json.hasNonNull("orderReference") ? json.path("orderReference").asText() : null;
        String receivingAccount = json.hasNonNull("receivingAccount") ? json.path("receivingAccount").asText() : null;

        return ApiResponse.ok(paymentService.handleWebhook(
                provider,
                signature,
                rawPayload,
                json.path("eventId").asText(null),
                json.path("paymentId").asText(null),
                json.path("status").asText(null),
                json.path("providerTransactionId").asText(null),
                paidAmount,
                orderReference,
                receivingAccount
        ));
    }

    @PostMapping("/{id}/reconcile")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Payment> reconcile(
            @PathVariable String id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok(paymentService.reconcilePendingPayment(id, principal.getUserId()));
    }

    @PostMapping("/{id}/confirm-manual")
    @PreAuthorize("hasAnyRole('SELLER','SUPER_ADMIN')")
    public ApiResponse<Payment> confirmManual(
            @PathVariable String id,
            @RequestBody Map<String, Object> body,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        String bankRef = body.get("bankTransactionRef") != null ? String.valueOf(body.get("bankTransactionRef")) : null;
        String note = body.get("note") != null ? String.valueOf(body.get("note")) : null;
        BigDecimal verifiedAmount = parseBigDecimal(body.get("verifiedAmount"));
        return ApiResponse.ok(paymentService.confirmManualBankTransfer(
                id, bankRef, verifiedAmount, note, actor.getUserId(), String.join(",", actor.getRoles())));
    }

    @PostMapping("/{id}/refund")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<Refund> refund(
            @PathVariable String id,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ApiResponse.ok(paymentService.refundPayment(
                id, body.get("reason"), actor.getUserId(), String.join(",", actor.getRoles())));
    }

    private BigDecimal parseBigDecimal(Object val) {
        if (val == null) return null;
        try {
            if (val instanceof Number n) return BigDecimal.valueOf(n.doubleValue());
            String s = String.valueOf(val).trim();
            return s.isEmpty() ? null : new BigDecimal(s);
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
