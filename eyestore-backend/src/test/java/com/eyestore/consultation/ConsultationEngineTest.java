package com.eyestore.consultation;

import com.eyestore.product.dto.ProductDtos.ProductView;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class ConsultationEngineTest {
    private final KeywordDictionary dictionary = new KeywordDictionary();
    private final IntentRecognizer intentRecognizer = new IntentRecognizer();
    private final BudgetExtractor budgetExtractor = new BudgetExtractor();
    private final OpticalAttributeExtractor attributeExtractor = new OpticalAttributeExtractor();
    private final RecommendationRuleEngine ruleEngine = new RecommendationRuleEngine(dictionary);

    @Test
    void parsesAccentedAndUnaccentedVietnameseKeywordsCorrectly() {
        String accented = dictionary.normalizeVietnamese(
                "Tôi bị cận 2 độ, thường xuyên làm việc với máy tính, muốn gọng nhẹ và giá dưới 1 triệu.");
        String unaccented = dictionary.normalizeVietnamese(
                "Toi bi can 2 do, thuong xuyen lam viec voi may tinh, muon gong nhe va gia duoi 1 trieu.");

        IntentRecognizer.IntentResult i1 = intentRecognizer.recognize(accented);
        IntentRecognizer.IntentResult i2 = intentRecognizer.recognize(unaccented);
        BudgetExtractor.BudgetRange b1 = budgetExtractor.extract(accented);
        OpticalAttributeExtractor.OpticalAttributes a1 = attributeExtractor.extract(accented);

        assertEquals("bluelight_glasses", i1.type());
        assertEquals(i1.type(), i2.type());
        assertEquals(-2.0, i1.myopiaDiopter());
        assertEquals("computer", i1.useCase());
        assertEquals("lightweight", a1.frameWeight());
        assertEquals(0, BigDecimal.valueOf(1_000_000).compareTo(b1.max()));
    }

    @Test
    void enforcesVerifiedUvFeatureCheck() {
        String norm = dictionary.normalizeVietnamese("Tôi cần kính chống tia UV");
        OpticalAttributeExtractor.OpticalAttributes attrs = attributeExtractor.extract(norm);
        IntentRecognizer.IntentResult intent = intentRecognizer.recognize(norm);
        BudgetExtractor.BudgetRange budget = budgetExtractor.extract(norm);

        ProductView noUv = new ProductView(
                "P1", "SKU1", "Classic", "B1", "Brand", "C1", "Cat", "kinh-can",
                BigDecimal.valueOf(900_000), BigDecimal.valueOf(800_000), 11, "VND",
                "Gọng thường", "Nhựa", "Tròn", "Đen", "50-18-140", 18, "Standard",
                "New", 10, 5, 0, 5, "ACTIVE", false, List.of("Bền"), List.of()
        );
        ProductView withUv = new ProductView(
                "P2", "SKU2", "Aviator UV400", "B1", "Brand", "C2", "Kính râm", "kinh-ram",
                BigDecimal.valueOf(1_200_000), BigDecimal.valueOf(1_000_000), 16, "VND",
                "Chống tia UV400", "Kim loại", "Aviator", "Vàng", "56-16-145", 19, "UV400",
                "Hot", 20, 5, 0, 5, "ACTIVE", true, List.of("UV400"), List.of()
        );

        var ranked = ruleEngine.rank(List.of(noUv, withUv), intent, budget, attrs);
        assertEquals(1, ranked.size());
        assertEquals("P2", ranked.get(0).product().id());
    }
}
