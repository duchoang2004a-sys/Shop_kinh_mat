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
public class CodPaymentAdapter implements PaymentProviderAdapter {
    private final AppProperties properties;
    private final AppSettingRepository settingRepository;

    public CodPaymentAdapter(AppProperties properties, AppSettingRepository settingRepository) {
        this.properties = properties;
        this.settingRepository = settingRepository;
    }

    @Override
    public PaymentProviderType supports() {
        return PaymentProviderType.COD;
    }

    @Override
    public AdapterInitiationResult initiate(Order order, String paymentId, String simulateOutcome) {
        boolean enabled = settingRepository.findById("payment_cod_enabled")
                .map(AppSetting::getSettingValue)
                .map(v -> Boolean.parseBoolean(v.trim()))
                .orElse(properties.getPayment().isCodEnabled());

        if (!enabled) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.PAYMENT_CONFIGURATION_MISSING,
                    "Thanh toán COD hiện không được kích hoạt.");
        }
        return new AdapterInitiationResult(
                PaymentStatus.AUTHORIZED,
                "cod_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10),
                null,
                false
        );
    }
}
