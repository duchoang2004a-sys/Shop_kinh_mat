package com.eyestore.payment;

import com.eyestore.audit.AppSetting;
import com.eyestore.audit.AppSettingRepository;
import com.eyestore.common.BusinessException;
import com.eyestore.common.ErrorCode;
import com.eyestore.config.AppProperties;
import com.eyestore.order.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class GooglePaySandboxAdapter implements PaymentProviderAdapter {
    private final AppProperties properties;
    private final AppSettingRepository settingRepository;

    public GooglePaySandboxAdapter(AppProperties properties, AppSettingRepository settingRepository) {
        this.properties = properties;
        this.settingRepository = settingRepository;
    }

    @Override
    public PaymentProviderType supports() {
        return PaymentProviderType.GOOGLE_PAY_TEST;
    }

    @Override
    public AdapterInitiationResult initiate(Order order, String paymentId, String simulateOutcome) {
        String env = settingRepository.findById("payment_google_pay_env")
                .map(AppSetting::getSettingValue)
                .filter(v -> !v.isBlank())
                .orElse(properties.getPayment().getGooglePayEnv());

        if (env == null || env.isBlank() || "DISABLED".equalsIgnoreCase(env.trim()) || "UNAVAILABLE".equalsIgnoreCase(env.trim())) {
            throw new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, ErrorCode.PAYMENT_CONFIGURATION_MISSING,
                    "Google Pay hiện không khả dụng hoặc chưa được cấu hình môi trường (TEST/PRODUCTION).");
        }
        String txId = "gpay_test_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        if ("CANCELLED".equalsIgnoreCase(simulateOutcome) || "CANCEL".equalsIgnoreCase(simulateOutcome)) {
            return new AdapterInitiationResult(PaymentStatus.FAILED, txId, "Người dùng đã hủy phiên thanh toán Google Pay Sandbox.", false);
        }
        if ("FAILED".equalsIgnoreCase(simulateOutcome) || "DECLINED".equalsIgnoreCase(simulateOutcome)) {
            return new AdapterInitiationResult(PaymentStatus.FAILED, txId, "Google Pay TEST từ chối giao dịch.", false);
        }
        if ("TIMEOUT".equalsIgnoreCase(simulateOutcome) || "PENDING".equalsIgnoreCase(simulateOutcome)) {
            return new AdapterInitiationResult(PaymentStatus.PENDING, txId, null, false);
        }
        return new AdapterInitiationResult(PaymentStatus.PENDING, txId, null, true);
    }
}
