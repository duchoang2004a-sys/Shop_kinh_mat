package com.eyestore;

import com.eyestore.domain.usecase.ValidateCheckoutUseCase;
import org.junit.Test;
import java.util.Collections;
import java.util.List;
import static org.junit.Assert.*;

public class ValidateCheckoutUseCaseTest {
    private final ValidateCheckoutUseCase useCase = new ValidateCheckoutUseCase();

    @Test
    public void validMapPinnedTwoTierCheckoutWithoutDistrictPasses() {
        ValidateCheckoutUseCase.ValidationResult res = useCase.validate(
                "Nguyen Van A", "0909123456", "a@eyestore.vn",
                "TP. Hồ Chí Minh", "", "Phường Bến Nghé", "12 Lê Lợi",
                10.7769, 106.7009, false, "BANK_TRANSFER_QR", List.of("item1")
        );
        assertTrue(res.valid);
    }

    @Test
    public void outsideVietnamCoordinatesFailValidation() {
        ValidateCheckoutUseCase.ValidationResult res = useCase.validate(
                "Nguyen Van A", "0909123456", "a@eyestore.vn",
                "TP.HCM", "", "Phường Bến Nghé", "12 Lê Lợi",
                35.6762, 139.6503, false, "COD", List.of("item1")
        );
        assertFalse(res.valid);
        assertTrue(res.message.contains("Việt Nam"));
    }

    @Test
    public void emptyCartFailsValidation() {
        ValidateCheckoutUseCase.ValidationResult res = useCase.validate(
                "Nguyen Van A", "0909123456", "a@eyestore.vn",
                "TP.HCM", "Quan 1", "Ben Nghe", "12 Le Loi",
                10.7769, 106.7009, false, "COD", Collections.emptyList()
        );
        assertFalse(res.valid);
    }

    @Test
    public void manualFallbackWithoutCoordinatesPassesWhenAddressComplete() {
        ValidateCheckoutUseCase.ValidationResult res = useCase.validate(
                "Nguyen Van A", "0909123456", "a@eyestore.vn",
                "Ha Noi", "Hoan Kiem", "Hang Bai", "55 Trang Tien",
                null, null, true, "GOOGLE_PAY", List.of("item1")
        );
        assertTrue(res.valid);
    }

    @Test
    public void missingCoordinatesWithoutManualFallbackFails() {
        ValidateCheckoutUseCase.ValidationResult res = useCase.validate(
                "Nguyen Van A", "0909123456", "a@eyestore.vn",
                "Ha Noi", "Hoan Kiem", "Hang Bai", "55 Trang Tien",
                null, null, false, "GOOGLE_PAY", List.of("item1")
        );
        assertFalse(res.valid);
    }
}
