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
public class VisaSandboxAdapter implements PaymentProviderAdapter {
    private final AppProperties properties;
    private final AppSettingRepository settingRepository;

    public VisaSandboxAdapter(AppProperties properties, AppSettingRepository settingRepository) {
        this.properties = properties;
        this.settingRepository = settingRepository;
    }

    @Override
    public PaymentProviderType supports() {
        return PaymentProviderType.VISA_SANDBOX;
    }

    @Override
    public AdapterInitiationResult initiate(Order order, String paymentId, String simulateOutcome) {
        boolean enabled = settingRepository.findById("payment_visa_sandbox_enabled")
                .map(AppSetting::getSettingValue)
                .map(v -> Boolean.parseBoolean(v.trim()))
                .orElse(properties.getPayment().isVisaSandboxEnabled());

        if (!enabled) {
            throw new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, ErrorCode.PAYMENT_CONFIGURATION_MISSING,
                    "Cổng Visa Sandbox hiện đang tắt trong cấu hình hệ thống.");
        }
        String txId = "visa_sbx_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        if ("FAILED".equalsIgnoreCase(simulateOutcome) || "DECLINED".equalsIgnoreCase(simulateOutcome)) {
            return new AdapterInitiationResult(PaymentStatus.FAILED, txId, "Thẻ Visa Sandbox bị từ chối.", false);
        }
        if ("TIMEOUT".equalsIgnoreCase(simulateOutcome) || "PENDING".equalsIgnoreCase(simulateOutcome)) {
            return new AdapterInitiationResult(PaymentStatus.PENDING, txId, null, false);
        }
        return new AdapterInitiationResult(PaymentStatus.PENDING, txId, null, true);
    }
}
