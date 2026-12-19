package com.eyestore;

import com.eyestore.data.model.ConsultationDto;
import com.eyestore.data.model.ProductDto;
import com.eyestore.domain.usecase.ConsultEyewearLocalUseCase;
import org.junit.Test;
import java.math.BigDecimal;
import java.util.List;
import static org.junit.Assert.*;

public class ConsultEyewearLocalUseCaseTest {
    private final ConsultEyewearLocalUseCase useCase = new ConsultEyewearLocalUseCase();

    @Test
    public void extractsMyopiaBudgetAndMaterialFromVietnameseQuery() {
        ProductDto match = new ProductDto();
        match.id = "p1";
        match.name = "AeroLite Titanium";
        match.material = "Titanium";
        match.weightGrams = 14;
        match.availableQuantity = 5;
        match.salePrice = new BigDecimal("890000");

        ProductDto tooExpensive = new ProductDto();
        tooExpensive.id = "p2";
        tooExpensive.name = "Luxury Acetate";
        tooExpensive.material = "Acetate";
        tooExpensive.availableQuantity = 3;
        tooExpensive.salePrice = new BigDecimal("2500000");

        ConsultationDto res = useCase.analyzeOffline(
                "Tôi bị cận -2.5 độ, hay dùng máy tính, thích gọng Titanium nhẹ dưới 1 triệu",
                List.of(match, tooExpensive)
        );

        assertFalse(res.analysis.needsFollowUp);
        assertEquals("Titanium", res.analysis.materialPreference);
        assertEquals("COMPUTER_BLUE_LIGHT", res.analysis.useCase);
        assertEquals(new BigDecimal("1000000"), res.analysis.budgetMax);
        assertEquals(1, res.recommendations.size());
        assertEquals("p1", res.recommendations.get(0).product.id);
    }

    @Test
    public void vagueQueryAsksFollowUpQuestions() {
        ConsultationDto res = useCase.analyzeOffline("tư vấn", List.of());
        assertTrue(res.analysis.needsFollowUp);
        assertFalse(res.followUpQuestions.isEmpty());
    }
}
