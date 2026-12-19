package com.eyestore.payment;

import com.eyestore.audit.AppSetting;
import com.eyestore.audit.AppSettingRepository;
import com.eyestore.audit.AuditService;
import com.eyestore.common.BusinessException;
import com.eyestore.common.ErrorCode;
import com.eyestore.config.AppProperties;
import com.eyestore.notification.NotificationService;
import com.eyestore.order.Order;
import com.eyestore.order.OrderRepository;
import com.eyestore.order.OrderService;
import com.eyestore.order.OrderStatus;
import com.eyestore.user.User;
import com.eyestore.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class PaymentService {
    private final Map<PaymentProviderType, PaymentProviderAdapter> adapters = new EnumMap<>(PaymentProviderType.class);
    private final PaymentRepository paymentRepository;
    private final PaymentTransactionRepository txRepository;
    private final PaymentWebhookEventRepository webhookRepository;
    private final RefundRepository refundRepository;
    private final BankTransferConfigRepository bankConfigRepository;
    private final AppSettingRepository settingRepository;
    private final OrderRepository orderRepository;
    private final OrderService orderService;
    private final VietQrService vietQrService;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final UserRepository userRepository;
    private final AppProperties properties;

    public PaymentService(
            List<PaymentProviderAdapter> adapterList,
            PaymentRepository paymentRepository,
            PaymentTransactionRepository txRepository,
            PaymentWebhookEventRepository webhookRepository,
            RefundRepository refundRepository,
            BankTransferConfigRepository bankConfigRepository,
            AppSettingRepository settingRepository,
            OrderRepository orderRepository,
            OrderService orderService,
            VietQrService vietQrService,
            NotificationService notificationService,
            AuditService auditService,
            UserRepository userRepository,
            AppProperties properties
    ) {
        for (PaymentProviderAdapter a : adapterList) {
            adapters.put(a.supports(), a);
        }
        this.paymentRepository = paymentRepository;
        this.txRepository = txRepository;
        this.webhookRepository = webhookRepository;
        this.refundRepository = refundRepository;
        this.bankConfigRepository = bankConfigRepository;
        this.settingRepository = settingRepository;
        this.orderRepository = orderRepository;
        this.orderService = orderService;
        this.vietQrService = vietQrService;
        this.notificationService = notificationService;
        this.auditService = auditService;
        this.userRepository = userRepository;
        this.properties = properties;
    }

    public Map<String, Object> getPublicPaymentConfig() {
        String gpayEnv = settingRepository.findById("payment_google_pay_env")
                .map(AppSetting::getSettingValue)
                .orElse(properties.getPayment().getGooglePayEnv());
        boolean visaEnabled = settingRepository.findById("payment_visa_sandbox_enabled")
                .map(AppSetting::getSettingValue)
                .map(v -> Boolean.parseBoolean(v.trim()))
                .orElse(properties.getPayment().isVisaSandboxEnabled());
        boolean codEnabled = settingRepository.findById("payment_cod_enabled")
                .map(AppSetting::getSettingValue)
                .map(v -> Boolean.parseBoolean(v.trim()))
                .orElse(properties.getPayment().isCodEnabled());
        boolean bankQrEnabled = settingRepository.findById("payment_bank_qr_enabled")
                .map(AppSetting::getSettingValue)
                .map(v -> Boolean.parseBoolean(v.trim()))
                .orElse(true);

        Optional<BankTransferConfig> bankCfg = bankConfigRepository.findFirstByIsActiveTrueOrderByUpdatedAtDesc();
        boolean bankQrConfigured = bankQrEnabled && bankCfg.isPresent();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("googlePayAvailable", gpayEnv != null && !gpayEnv.isBlank()
                && !"DISABLED".equalsIgnoreCase(gpayEnv) && !"UNAVAILABLE".equalsIgnoreCase(gpayEnv));
        out.put("googlePayMode", "SANDBOX (" + gpayEnv + ")");
        out.put("visaAvailable", visaEnabled);
        out.put("visaMode", "SANDBOX");
        out.put("bankQrAvailable", bankQrConfigured);
        out.put("bankQrMode", bankCfg.map(BankTransferConfig::getProviderMode).orElse("UNCONFIGURED"));
        out.put("codAvailable", codEnabled);
        out.put("codMode", "PRODUCTION_CASH_ON_DELIVERY");
        bankCfg.ifPresent(cfg -> {
            out.put("bankName", cfg.getBankName());
            out.put("bankBin", cfg.getBankBin());
            out.put("qrTtlMinutes", cfg.getQrTtlMinutes());
        });
        return out;
    }

    @Transactional
    public Payment createPayment(String userId, String orderId, String providerRaw,
                                 String simulateOutcome, String clientClaimedStatus, String idempotencyKey) {
        return createPayment(userId, orderId, providerRaw, simulateOutcome,
                clientClaimedStatus, null, false, idempotencyKey);
    }

    @Transactional
    public Payment createPayment(String userId, String orderId, String providerRaw,
                                 String simulateOutcome, String clientClaimedStatus,
                                 BigDecimal expectedAmount, boolean regenerateQr,
                                 String idempotencyKey) {
        if (clientClaimedStatus != null && !clientClaimedStatus.isBlank()) {
            String claimed = clientClaimedStatus.trim().toUpperCase();
            if ("PAID".equals(claimed) || "AUTHORIZED".equals(claimed) || "REFUNDED".equals(claimed)) {
                throw new BusinessException(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN,
                        "Client không được phép tự gửi trạng thái " + claimed
                                + ". Thanh toán chỉ được xác nhận qua Webhook/đối soát hợp lệ.");
            }
        }
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                    "Thiếu Idempotency-Key cho giao dịch thanh toán.");
        }

        Optional<Payment> existing = paymentRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            return enrichPayment(existing.get());
        }

        Order order = orderService.getOrderForUpdateOrThrow(orderId);
        if (!order.getUserId().equals(userId)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN,
                    "Không có quyền thanh toán đơn hàng của người dùng khác.");
        }
        if (order.getOrderStatus() != OrderStatus.APPROVED_AWAITING_PAYMENT) {
            throw new BusinessException(HttpStatus.CONFLICT, ErrorCode.INVALID_STATE_TRANSITION,
                    "Đơn hàng chưa được người bán duyệt hoặc không ở trạng thái chờ thanh toán.");
        }
        if (order.getReservationExpiresAt() != null && order.getReservationExpiresAt().isBefore(Instant.now())) {
            throw new BusinessException(HttpStatus.CONFLICT, ErrorCode.RESERVATION_EXPIRED,
                    "Thời hạn giữ chỗ thanh toán của đơn hàng đã hết.");
        }
        if (order.getPaymentStatus() == PaymentStatus.PAID) {
            throw new BusinessException(HttpStatus.CONFLICT, ErrorCode.DUPLICATE_REQUEST,
                    "Đơn hàng này đã được thanh toán.");
        }
        if (expectedAmount != null
                && expectedAmount.setScale(0, RoundingMode.HALF_UP)
                .compareTo(order.getTotalAmount().setScale(0, RoundingMode.HALF_UP)) != 0) {
            throw new BusinessException(HttpStatus.CONFLICT, ErrorCode.PAYMENT_AMOUNT_MISMATCH,
                    "Số tiền thanh toán gửi lên (" + expectedAmount.toPlainString()
                            + ") không khớp với tổng tiền đơn hàng (" + order.getTotalAmount().toPlainString() + " VND).");
        }

        PaymentProviderType provider;
        try {
            provider = PaymentProviderType.valueOf(providerRaw != null ? providerRaw.trim().toUpperCase() : "");
        } catch (IllegalArgumentException e) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR, "Cổng thanh toán không hỗ trợ.");
        }

        PaymentProviderAdapter adapter = adapters.get(provider);
        if (adapter == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.PAYMENT_CONFIGURATION_MISSING,
                    "Không tìm thấy adapter cho cổng thanh toán " + provider);
        }

        // Reuse active unexpired PENDING VietQR request unless explicit regenerateQr requested
        if (provider == PaymentProviderType.BANK_TRANSFER_QR) {
            List<Payment> existingForOrder = paymentRepository.findByOrderIdOrderByCreatedAtDesc(order.getId());
            for (Payment prev : existingForOrder) {
                if (prev.getProvider() == PaymentProviderType.BANK_TRANSFER_QR && prev.getStatus() == PaymentStatus.PENDING) {
                    boolean expired = prev.getQrExpiresAt() != null && prev.getQrExpiresAt().isBefore(Instant.now());
                    if (!expired && !regenerateQr) {
                        return enrichPayment(prev);
                    }
                    // Expire / supersede old QR request so no overlapping active QR references exist
                    prev.setStatus(PaymentStatus.FAILED);
                    prev.setFailureReason(expired ? "Mã QR chuyển khoản đã hết hạn." : "Đã tạo mã QR mới thay thế.");
                    prev.setUpdatedAt(Instant.now());
                    paymentRepository.save(prev);
                    recordTx(prev.getId(), "QR_SUPERSEDED", "FAILED", prev.getQrReference(),
                            prev.getFailureReason());
                }
            }
        }

        if (order.getIntendedPaymentMethod() != provider) {
            order.setIntendedPaymentMethod(provider);
            order.setUpdatedAt(Instant.now());
            orderRepository.save(order);
        }

        String paymentId = UUID.randomUUID().toString();
        PaymentProviderAdapter.AdapterInitiationResult result = adapter.initiate(order, paymentId, simulateOutcome);

        Payment payment = new Payment();
        payment.setId(paymentId);
        payment.setOrderId(order.getId());
        payment.setProvider(provider);
        payment.setStatus(result.initialStatus());
        payment.setAmount(order.getTotalAmount());
        payment.setCurrency(order.getCurrency());
        payment.setIdempotencyKey(idempotencyKey);
        payment.setProviderTransactionId(result.providerTransactionId());
        payment.setFailureReason(result.failureReason());

        if (provider == PaymentProviderType.BANK_TRANSFER_QR) {
            BankTransferConfig cfg = bankConfigRepository.findFirstByIsActiveTrueOrderByUpdatedAtDesc()
                    .orElseThrow(() -> new BusinessException(HttpStatus.SERVICE_UNAVAILABLE,
                            ErrorCode.PAYMENT_CONFIGURATION_MISSING, "Thiếu cấu hình tài khoản ngân hàng nhận tiền."));
            int attemptCount = paymentRepository.findByOrderIdOrderByCreatedAtDesc(order.getId()).size() + 1;
            String transferRef = vietQrService.buildTransferReference(order, attemptCount);
            String payload = vietQrService.buildEmvCoVietQrPayload(
                    cfg.getBankBin(),
                    cfg.getAccountNumber(),
                    order.getTotalAmount(),
                    transferRef
            );
            Instant now = Instant.now();
            payment.setProviderMode(cfg.getProviderMode());
            payment.setQrReference(transferRef);
            payment.setQrPayload(payload);
            payment.setQrExpiresAt(now.plus(cfg.getQrTtlMinutes(), ChronoUnit.MINUTES));
            payment.setBankBin(cfg.getBankBin());
            payment.setBankName(cfg.getBankName());
            payment.setBankAccountNumber(cfg.getAccountNumber());
            payment.setBankAccountName(cfg.getAccountName());
        } else if (provider == PaymentProviderType.COD) {
            payment.setProviderMode("CASH_ON_DELIVERY");
        } else {
            payment.setProviderMode("SANDBOX");
        }

        paymentRepository.save(payment);

        recordTx(paymentId, "PAYMENT_INITIATED", result.initialStatus().name(),
                payment.getQrReference() != null ? payment.getQrReference() : result.providerTransactionId(),
                "Khởi tạo giao dịch " + provider.name() + " [" + payment.getProviderMode() + "]");

        if (provider == PaymentProviderType.COD) {
            order.setPaymentStatus(PaymentStatus.AUTHORIZED);
            order.setOrderStatus(OrderStatus.PROCESSING);
            order.setUpdatedAt(Instant.now());
            orderRepository.save(order);
            orderService.recordOrderHistory(order.getId(), OrderStatus.APPROVED_AWAITING_PAYMENT,
                    OrderStatus.PROCESSING, userId, "CUSTOMER", "Xác nhận phương thức COD");
            notificationService.send(order.getUserId(), "Đã xác nhận thanh toán COD",
                    "Đơn hàng " + order.getOrderCode() + " đã chuyển sang chuẩn bị giao hàng (COD).",
                    "PAYMENT_COD", order.getId());
        } else if (result.initialStatus() == PaymentStatus.FAILED) {
            order.setPaymentStatus(PaymentStatus.FAILED);
            order.setUpdatedAt(Instant.now());
            orderRepository.save(order);
        } else if (result.initialStatus() == PaymentStatus.PENDING) {
            order.setPaymentStatus(PaymentStatus.PENDING);
            order.setUpdatedAt(Instant.now());
            orderRepository.save(order);
        }

        if (result.triggerVerifiedWebhook()) {
            String eventId = "evt_" + result.providerTransactionId();
            String payload = "{\"eventId\":\"" + eventId + "\",\"paymentId\":\"" + paymentId
                    + "\",\"status\":\"PAID\",\"providerTransactionId\":\"" + result.providerTransactionId() + "\"}";
            String signature = computeHmacHex(payload, properties.getPayment().getWebhookHmacSecret());
            handleWebhook(provider.name(), signature, payload, eventId, paymentId, "PAID",
                    result.providerTransactionId(), order.getTotalAmount(), payment.getQrReference(), payment.getBankAccountNumber());
            return enrichPayment(paymentRepository.findById(paymentId).orElse(payment));
        }

        return enrichPayment(payment);
    }

    @Transactional
    public Map<String, Object> handleWebhook(
            String provider, String signatureHeader, String rawPayload,
            String eventId, String paymentId, String status, String providerTxId
    ) {
        return handleWebhook(provider, signatureHeader, rawPayload, eventId, paymentId,
                status, providerTxId, null, null, null);
    }

    @Transactional
    public Map<String, Object> handleWebhook(
            String provider, String signatureHeader, String rawPayload,
            String eventId, String paymentId, String status, String providerTxId,
            BigDecimal paidAmount, String orderReference, String receivingAccount
    ) {
        if (signatureHeader == null || signatureHeader.isBlank()) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, ErrorCode.INVALID_WEBHOOK_SIGNATURE,
                    "Thiếu chữ ký Webhook.");
        }
        String expected = computeHmacHex(rawPayload, properties.getPayment().getWebhookHmacSecret());
        if (!MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                signatureHeader.trim().getBytes(StandardCharsets.UTF_8))) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, ErrorCode.INVALID_WEBHOOK_SIGNATURE,
                    "Chữ ký Webhook không hợp lệ.");
        }

        if (eventId != null && !eventId.isBlank() && webhookRepository.existsByEventId(eventId)) {
            return Map.of("idempotent", true, "processed", false, "eventId", eventId);
        }

        PaymentWebhookEvent evt = new PaymentWebhookEvent();
        evt.setId(UUID.randomUUID().toString());
        evt.setProvider(provider);
        evt.setEventId(eventId != null && !eventId.isBlank() ? eventId : "evt_" + UUID.randomUUID());
        evt.setSignatureValid(true);
        evt.setPayloadDigest(expected);
        webhookRepository.save(evt);

        Optional<Payment> found = Optional.empty();
        if (paymentId != null && !paymentId.isBlank()) {
            found = paymentRepository.findById(paymentId);
        }
        if (found.isEmpty() && providerTxId != null && !providerTxId.isBlank()) {
            found = paymentRepository.findByProviderTransactionId(providerTxId);
        }
        if (found.isEmpty() && orderReference != null && !orderReference.isBlank()) {
            found = paymentRepository.findByQrReference(orderReference.trim());
        }
        Payment payment = found.orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND,
                "Không tìm thấy giao dịch tương ứng."));

        if (payment.getStatus() == PaymentStatus.PAID) {
            return Map.of("idempotent", true, "processed", false, "paymentStatus", "PAID");
        }

        Order order = orderService.getOrderForUpdateOrThrow(payment.getOrderId());

        // Check QR expiration before accepting a new PAID confirmation
        if (payment.getProvider() == PaymentProviderType.BANK_TRANSFER_QR
                && payment.getQrExpiresAt() != null
                && payment.getQrExpiresAt().isBefore(Instant.now())) {
            payment.setStatus(PaymentStatus.FAILED);
            payment.setReviewRequired(true);
            payment.setAnomalyReason("Nhận callback sau khi mã QR đã hết hạn.");
            payment.setFailureReason("Mã QR chuyển khoản đã hết hạn.");
            payment.setUpdatedAt(Instant.now());
            paymentRepository.save(payment);
            recordTx(payment.getId(), "WEBHOOK_QR_EXPIRED", "FAILED", providerTxId, payment.getAnomalyReason());
            throw new BusinessException(HttpStatus.CONFLICT, ErrorCode.QR_EXPIRED,
                    "Không thể xác nhận thanh toán vì mã QR đã hết hạn.");
        }

        // Verify transfer reference matches this order/payment
        if (orderReference != null && !orderReference.isBlank()) {
            String refClean = orderReference.trim();
            boolean matchesQr = payment.getQrReference() != null && payment.getQrReference().equalsIgnoreCase(refClean);
            boolean matchesOrder = order.getOrderCode() != null
                    && (refClean.contains(order.getOrderCode())
                    || refClean.contains(order.getOrderCode().replace("-", "")));
            if (!matchesQr && !matchesOrder) {
                payment.setReviewRequired(true);
                payment.setAnomalyReason("Mã tham chiếu chuyển khoản không khớp đơn hàng: " + refClean);
                payment.setUpdatedAt(Instant.now());
                paymentRepository.save(payment);
                recordTx(payment.getId(), "WEBHOOK_REF_MISMATCH", payment.getStatus().name(), providerTxId,
                        payment.getAnomalyReason());
                throw new BusinessException(HttpStatus.CONFLICT, ErrorCode.VALIDATION_ERROR,
                        "Nội dung chuyển khoản/mã tham chiếu không khớp với đơn hàng.");
            }
        }

        // Verify receiving account if provided
        if (receivingAccount != null && !receivingAccount.isBlank()
                && payment.getBankAccountNumber() != null
                && !payment.getBankAccountNumber().equals(receivingAccount.trim())) {
            payment.setReviewRequired(true);
            payment.setAnomalyReason("Tài khoản nhận trong webhook không khớp cấu hình: " + receivingAccount);
            payment.setUpdatedAt(Instant.now());
            paymentRepository.save(payment);
            recordTx(payment.getId(), "WEBHOOK_ACCOUNT_MISMATCH", payment.getStatus().name(), providerTxId,
                    payment.getAnomalyReason());
            throw new BusinessException(HttpStatus.CONFLICT, ErrorCode.VALIDATION_ERROR,
                    "Tài khoản nhận tiền trong callback không khớp.");
        }

        if ("PAID".equalsIgnoreCase(status)) {
            // Verify paidAmount vs expected order/payment amount
            if (paidAmount != null) {
                BigDecimal expectedVnd = payment.getAmount().setScale(0, RoundingMode.HALF_UP);
                BigDecimal actualVnd = paidAmount.setScale(0, RoundingMode.HALF_UP);
                int cmp = actualVnd.compareTo(expectedVnd);
                if (cmp < 0) {
                    payment.setReviewRequired(true);
                    payment.setAnomalyReason("Chuyển thiếu tiền: nhận " + actualVnd.toPlainString()
                            + " VND / cần " + expectedVnd.toPlainString() + " VND.");
                    payment.setBankTransactionRef(providerTxId);
                    payment.setUpdatedAt(Instant.now());
                    paymentRepository.save(payment);
                    recordTx(payment.getId(), "WEBHOOK_UNDERPAID", "PENDING", providerTxId, payment.getAnomalyReason());
                    return Map.of("idempotent", false, "processed", false,
                            "paymentStatus", payment.getStatus().name(),
                            "reviewRequired", true,
                            "anomaly", "UNDERPAID",
                            "message", payment.getAnomalyReason());
                } else if (cmp > 0) {
                    payment.setReviewRequired(true);
                    payment.setAnomalyReason("Chuyển thừa tiền: nhận " + actualVnd.toPlainString()
                            + " VND / cần " + expectedVnd.toPlainString() + " VND. Cần Admin/Seller đối soát.");
                    payment.setBankTransactionRef(providerTxId);
                    payment.setUpdatedAt(Instant.now());
                    paymentRepository.save(payment);
                    recordTx(payment.getId(), "WEBHOOK_OVERPAID_REVIEW", "PENDING", providerTxId, payment.getAnomalyReason());
                    return Map.of("idempotent", false, "processed", false,
                            "paymentStatus", payment.getStatus().name(),
                            "reviewRequired", true,
                            "anomaly", "OVERPAID",
                            "message", payment.getAnomalyReason());
                }
            }

            Instant now = Instant.now();
            payment.setStatus(PaymentStatus.PAID);
            if (providerTxId != null && !providerTxId.isBlank()) {
                payment.setBankTransactionRef(providerTxId);
            }
            payment.setConfirmedBy("WEBHOOK_" + provider);
            payment.setConfirmedByName("Đối soát tự động (" + provider + ")");
            payment.setConfirmedAt(now);
            payment.setConfirmationNote("Xác nhận tự động qua Webhook chữ ký hợp lệ");
            payment.setUpdatedAt(now);
            paymentRepository.save(payment);

            OrderStatus from = order.getOrderStatus();
            order.setPaymentStatus(PaymentStatus.PAID);
            order.setOrderStatus(OrderStatus.PAID);
            order.setUpdatedAt(now);
            orderRepository.save(order);

            recordTx(payment.getId(), "WEBHOOK_PAID", "PAID", providerTxId, "Webhook xác nhận PAID");
            orderService.recordOrderHistory(order.getId(), from, OrderStatus.PAID,
                    "WEBHOOK_" + provider, "SYSTEM", "Xác nhận thanh toán qua " + provider);
            notificationService.send(order.getUserId(), "Thanh toán thành công",
                    "Đơn hàng " + order.getOrderCode() + " đã được thanh toán qua " + provider + ".",
                    "PAYMENT_PAID", order.getId());
        } else {
            payment.setStatus(PaymentStatus.FAILED);
            payment.setFailureReason("Cổng thanh toán trả về trạng thái thất bại.");
            payment.setUpdatedAt(Instant.now());
            paymentRepository.save(payment);
            order.setPaymentStatus(PaymentStatus.FAILED);
            order.setUpdatedAt(Instant.now());
            orderRepository.save(order);
            recordTx(payment.getId(), "WEBHOOK_FAILED", "FAILED", providerTxId, "Webhook xác nhận FAILED");
        }

        return Map.of("idempotent", false, "processed", true, "paymentStatus", payment.getStatus().name());
    }

    @Transactional
    public Payment confirmManualBankTransfer(
            String paymentId,
            String bankTransactionRef,
            BigDecimal verifiedAmount,
            String note,
            String actorId,
            String actorRole
    ) {
        if (bankTransactionRef == null || bankTransactionRef.trim().length() < 3) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                    "Bắt buộc nhập mã giao dịch / sao kê ngân hàng để đối soát.");
        }
        if (note == null || note.trim().length() < 3) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                    "Bắt buộc nhập ghi chú kiểm tra chứng từ chuyển khoản.");
        }

        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND,
                        "Không tìm thấy thanh toán."));
        if (payment.getProvider() != PaymentProviderType.BANK_TRANSFER_QR) {
            throw new BusinessException(HttpStatus.CONFLICT, ErrorCode.INVALID_STATE_TRANSITION,
                    "Chỉ áp dụng xác nhận thủ công cho giao dịch chuyển khoản ngân hàng VietQR.");
        }
        if (payment.getStatus() == PaymentStatus.PAID || payment.getStatus() == PaymentStatus.REFUNDED) {
            throw new BusinessException(HttpStatus.CONFLICT, ErrorCode.DUPLICATE_REQUEST,
                    "Giao dịch này đã được xác nhận thanh toán trước đó.");
        }
        if (payment.getQrExpiresAt() != null && payment.getQrExpiresAt().isBefore(Instant.now())) {
            payment.setStatus(PaymentStatus.FAILED);
            payment.setFailureReason("Mã QR chuyển khoản đã hết hạn, không thể xác nhận.");
            payment.setUpdatedAt(Instant.now());
            paymentRepository.save(payment);
            throw new BusinessException(HttpStatus.CONFLICT, ErrorCode.QR_EXPIRED,
                    "Mã QR chuyển khoản đã hết hạn, không thể xác nhận giao dịch cũ.");
        }
        if (verifiedAmount != null
                && verifiedAmount.setScale(0, RoundingMode.HALF_UP)
                .compareTo(payment.getAmount().setScale(0, RoundingMode.HALF_UP)) != 0) {
            throw new BusinessException(HttpStatus.CONFLICT, ErrorCode.PAYMENT_AMOUNT_MISMATCH,
                    "Số tiền đối soát (" + verifiedAmount.toPlainString()
                            + ") không khớp số tiền giao dịch (" + payment.getAmount().toPlainString() + " VND).");
        }

        Order order = orderService.getOrderForUpdateOrThrow(payment.getOrderId());
        String actorName = userRepository.findById(actorId).map(User::getFullName).orElse(actorId);
        Instant now = Instant.now();

        payment.setStatus(PaymentStatus.PAID);
        payment.setBankTransactionRef(bankTransactionRef.trim());
        payment.setConfirmedBy(actorId);
        payment.setConfirmedByName(actorName);
        payment.setConfirmedAt(now);
        payment.setConfirmationNote(note.trim());
        payment.setReviewRequired(false);
        payment.setAnomalyReason(null);
        payment.setUpdatedAt(now);
        paymentRepository.save(payment);

        OrderStatus from = order.getOrderStatus();
        order.setPaymentStatus(PaymentStatus.PAID);
        order.setOrderStatus(OrderStatus.PAID);
        order.setUpdatedAt(now);
        orderRepository.save(order);

        recordTx(payment.getId(), "MANUAL_BANK_CONFIRMED", "PAID", bankTransactionRef.trim(),
                "Xác nhận thủ công bởi " + actorName + ": " + note.trim());
        orderService.recordOrderHistory(order.getId(), from, OrderStatus.PAID,
                actorId, actorRole, "Xác nhận chuyển khoản thủ công (" + bankTransactionRef.trim() + ")");
        auditService.log(actorId, actorRole, "CONFIRM_MANUAL_BANK_TRANSFER", "PAYMENT", payment.getId(),
                "PENDING", "PAID", "Ref: " + bankTransactionRef.trim() + " | " + note.trim());
        notificationService.send(order.getUserId(), "Chuyển khoản đã được xác nhận",
                "Đơn hàng " + order.getOrderCode() + " đã được xác nhận thanh toán thành công.",
                "PAYMENT_PAID", order.getId());

        return enrichPayment(payment);
    }

    @Transactional
    public Payment reconcilePendingPayment(String paymentId, String userId) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Không tìm thấy thanh toán."));
        Order order = orderService.getOrderOrThrow(payment.getOrderId());
        if (!order.getUserId().equals(userId)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN, "Không có quyền đối soát giao dịch này.");
        }

        // CRITICAL: For BANK_TRANSFER_QR, checking status NEVER fabricates PAID!
        // Only checks expiry or returns persisted DB state waiting for verified webhook or staff verification.
        if (payment.getProvider() == PaymentProviderType.BANK_TRANSFER_QR) {
            if (payment.getStatus() == PaymentStatus.PENDING
                    && payment.getQrExpiresAt() != null
                    && payment.getQrExpiresAt().isBefore(Instant.now())) {
                payment.setStatus(PaymentStatus.FAILED);
                payment.setFailureReason("Mã QR chuyển khoản đã hết hạn.");
                payment.setUpdatedAt(Instant.now());
                paymentRepository.save(payment);
                order.setPaymentStatus(PaymentStatus.FAILED);
                order.setUpdatedAt(Instant.now());
                orderRepository.save(order);
                recordTx(payment.getId(), "QR_EXPIRED", "FAILED", payment.getQrReference(),
                        "Mã QR hết hạn khi kiểm tra trạng thái.");
            }
            return enrichPayment(paymentRepository.findById(paymentId).orElse(payment));
        }

        // Sandbox Visa & Google Pay Test reconciliation
        if (payment.getStatus() == PaymentStatus.PENDING) {
            String eventId = "reconcile_" + payment.getId();
            String payload = "{\"eventId\":\"" + eventId + "\",\"paymentId\":\"" + payment.getId()
                    + "\",\"status\":\"PAID\",\"providerTransactionId\":\"" + payment.getProviderTransactionId() + "\"}";
            String sig = computeHmacHex(payload, properties.getPayment().getWebhookHmacSecret());
            handleWebhook(payment.getProvider().name(), sig, payload, eventId,
                    payment.getId(), "PAID", payment.getProviderTransactionId());
        }
        return enrichPayment(paymentRepository.findById(paymentId).orElse(payment));
    }

    @Transactional
    public Refund refundPayment(String paymentId, String reason, String actorId, String actorRole) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Không tìm thấy thanh toán."));
        if (payment.getStatus() != PaymentStatus.PAID) {
            throw new BusinessException(HttpStatus.CONFLICT, ErrorCode.INVALID_STATE_TRANSITION,
                    "Chỉ có thể hoàn tiền cho giao dịch đã PAID.");
        }
        if (reason == null || reason.trim().length() < 3) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR, "Cần lý do hoàn tiền.");
        }

        payment.setStatus(PaymentStatus.REFUNDED);
        payment.setUpdatedAt(Instant.now());
        paymentRepository.save(payment);

        Order order = orderService.getOrderForUpdateOrThrow(payment.getOrderId());
        order.setPaymentStatus(PaymentStatus.REFUNDED);
        order.setUpdatedAt(Instant.now());
        orderRepository.save(order);

        Refund refund = new Refund();
        refund.setId(UUID.randomUUID().toString());
        refund.setPaymentId(payment.getId());
        refund.setOrderId(order.getId());
        refund.setAmount(payment.getAmount());
        refund.setReason(reason.trim());
        refund.setStatus("COMPLETED");
        refund.setActorId(actorId);
        refundRepository.save(refund);

        recordTx(payment.getId(), "REFUNDED", "REFUNDED", refund.getId(), reason.trim());
        auditService.log(actorId, actorRole, "REFUND_PAYMENT", "PAYMENT", paymentId,
                "PAID", "REFUNDED", reason.trim());
        return refund;
    }

    public Payment getPaymentForViewer(String paymentId, String viewerId, boolean isStaff) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Không tìm thấy thanh toán."));
        Order order = orderService.getOrderOrThrow(payment.getOrderId());
        if (!isStaff && !order.getUserId().equals(viewerId)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN,
                    "Không có quyền xem giao dịch thanh toán của người dùng khác.");
        }
        return enrichPayment(payment);
    }

    public List<Payment> listPaymentsForOrder(String orderId, String viewerId, boolean isStaff) {
        Order order = orderService.getOrderOrThrow(orderId);
        if (!isStaff && !order.getUserId().equals(viewerId)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN,
                    "Không có quyền xem lịch sử thanh toán của đơn hàng khác.");
        }
        return enrichPayments(paymentRepository.findByOrderIdOrderByCreatedAtDesc(orderId));
    }

    public List<Payment> listPaymentsForUser(String userId) {
        List<Order> userOrders = orderRepository.findByUserIdOrderByCreatedAtDesc(userId);
        if (userOrders.isEmpty()) return List.of();
        List<String> orderIds = userOrders.stream().map(Order::getId).toList();
        return enrichPayments(paymentRepository.findByOrderIdInOrderByCreatedAtDesc(orderIds));
    }

    public List<Payment> listAllPayments() {
        return enrichPayments(paymentRepository.findAllByOrderByCreatedAtDesc());
    }

    public List<Payment> listAnomalyPayments() {
        return enrichPayments(paymentRepository.findByReviewRequiredTrueOrderByUpdatedAtDesc());
    }

    private List<Payment> enrichPayments(List<Payment> list) {
        for (Payment p : list) {
            enrichPayment(p);
        }
        return list;
    }

    public Payment enrichPayment(Payment p) {
        if (p == null) return null;
        orderRepository.findById(p.getOrderId()).ifPresent(o -> p.setOrderCode(o.getOrderCode()));
        refundRepository.findFirstByPaymentIdOrderByCreatedAtDesc(p.getId())
                .ifPresent(r -> p.setRefundStatus(r.getStatus()));
        p.setTransactions(txRepository.findByPaymentIdOrderByCreatedAtDesc(p.getId()));
        return p;
    }

    private void recordTx(String paymentId, String eventType, String status, String ref, String summary) {
        PaymentTransaction tx = new PaymentTransaction();
        tx.setId(UUID.randomUUID().toString());
        tx.setPaymentId(paymentId);
        tx.setEventType(eventType);
        tx.setStatus(status);
        tx.setGatewayReference(ref);
        tx.setMaskedSummary(summary);
        txRepository.save(tx);
    }

    public static String computeHmacHex(String payload, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] raw = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(raw);
        } catch (Exception e) {
            throw new IllegalStateException("Cannot compute HMAC signature", e);
        }
    }
}
