package com.eyestore.domain.usecase;

import com.eyestore.core.utils.ValidationUtils;
import com.eyestore.domain.rules.VietnamAddressCatalog;

import java.util.List;

public class ValidateCheckoutUseCase {
    public ValidationResult validate(
            String recipientName,
            String recipientPhone,
            String recipientEmail,
            String province,
            String district,
            String ward,
            String streetAddress,
            Double latitude,
            Double longitude,
            boolean manualFallback,
            String paymentMethod,
            List<?> items
    ) {
        if (items == null || items.isEmpty()) {
            return ValidationResult.fail("Vui lòng chọn ít nhất một sản phẩm để thanh toán.");
        }
        if (isBlank(recipientName)) {
            return ValidationResult.fail("Vui lòng nhập họ tên người nhận.");
        }
        if (!ValidationUtils.isValidPhone(recipientPhone)) {
            return ValidationResult.fail("Số điện thoại người nhận không hợp lệ.");
        }
        if (!ValidationUtils.isValidEmail(recipientEmail)) {
            return ValidationResult.fail("Email nhận thông tin đơn hàng không hợp lệ.");
        }
        if (isBlank(province) || isBlank(ward) || isBlank(streetAddress)) {
            return ValidationResult.fail("Vui lòng chọn Tỉnh/Thành phố, Phường/Xã và nhập số nhà, tên đường.");
        }
        if (!manualFallback) {
            if (!ValidationUtils.isValidCoordinates(latitude, longitude)) {
                return ValidationResult.fail("Vui lòng chọn vị trí giao hàng trên bản đồ hoặc bật nhập địa chỉ thủ công.");
            }
            if (!VietnamAddressCatalog.isWithinVietnamServiceArea(latitude, longitude)) {
                return ValidationResult.fail("Vị trí đã chọn nằm ngoài phạm vi phục vụ giao hàng tại Việt Nam.");
            }
        }
        if (isBlank(paymentMethod)) {
            return ValidationResult.fail("Vui lòng chọn phương thức thanh toán.");
        }
        return ValidationResult.ok();
    }

    private boolean isBlank(String val) {
        return val == null || val.trim().isEmpty();
    }

    public static class ValidationResult {
        public final boolean valid;
        public final String message;

        private ValidationResult(boolean valid, String message) {
            this.valid = valid;
            this.message = message;
        }

        public static ValidationResult ok() {
            return new ValidationResult(true, "");
        }

        public static ValidationResult fail(String message) {
            return new ValidationResult(false, message);
        }
    }
}
