package com.eyestore.payment;

import com.eyestore.audit.AppSetting;
import com.eyestore.audit.AppSettingRepository;
import com.eyestore.common.BusinessException;
import com.eyestore.common.ErrorCode;
import com.eyestore.order.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class BankTransferQrAdapter implements PaymentProviderAdapter {
    private final BankTransferConfigRepository configRepository;
    private final AppSettingRepository settingRepository;

    public BankTransferQrAdapter(
            BankTransferConfigRepository configRepository,
            AppSettingRepository settingRepository
    ) {
        this.configRepository = configRepository;
        this.settingRepository = settingRepository;
    }

    @Override
    public PaymentProviderType supports() {
        return PaymentProviderType.BANK_TRANSFER_QR;
    }

    @Override
    public AdapterInitiationResult initiate(Order order, String paymentId, String simulateOutcome) {
        boolean enabled = settingRepository.findById("payment_bank_qr_enabled")
                .map(AppSetting::getSettingValue)
                .map(v -> !"false".equalsIgnoreCase(v.trim()))
                .orElse(true);
        if (!enabled) {
            throw new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, ErrorCode.PAYMENT_CONFIGURATION_MISSING,
                    "Phương thức chuyển khoản VietQR hiện đang tắt trong cấu hình hệ thống.");
        }

        BankTransferConfig cfg = configRepository.findFirstByIsActiveTrueOrderByUpdatedAtDesc()
                .orElseThrow(() -> new BusinessException(HttpStatus.SERVICE_UNAVAILABLE,
                        ErrorCode.PAYMENT_CONFIGURATION_MISSING,
                        "Chưa cấu hình tài khoản ngân hàng nhận tiền để sinh mã VietQR."));

        if (cfg.getAccountNumber() == null || cfg.getAccountNumber().isBlank()
                || cfg.getBankBin() == null || cfg.getBankBin().isBlank()) {
            throw new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, ErrorCode.PAYMENT_CONFIGURATION_MISSING,
                    "Thông tin tài khoản ngân hàng nhận tiền chưa đầy đủ.");
        }

        String txId = "vqr_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        // Bank transfer QR NEVER auto-marks PAID on generation/scan.
        // Only explicit SANDBOX_SUCCESS when providerMode == SANDBOX may trigger sandbox webhook.
        boolean sandboxAuto = "SANDBOX".equalsIgnoreCase(cfg.getProviderMode())
                && "SANDBOX_SUCCESS".equalsIgnoreCase(simulateOutcome);
        if ("SANDBOX_FAILED".equalsIgnoreCase(simulateOutcome)) {
            return new AdapterInitiationResult(PaymentStatus.FAILED, txId,
                    "Mô phỏng Sandbox: giao dịch chuyển khoản bị hủy/thất bại.", false);
        }
        return new AdapterInitiationResult(PaymentStatus.PENDING, txId, null, sandboxAuto);
    }
}
