package com.eyestore.consultation;

import com.eyestore.product.dto.ProductDtos.ProductView;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class RecommendationRuleEngine {
    private final KeywordDictionary dictionary;

    public RecommendationRuleEngine(KeywordDictionary dictionary) {
        this.dictionary = dictionary;
    }

    public List<ScoredRecommendation> rank(
            List<ProductView> candidates,
            IntentRecognizer.IntentResult intent,
            BudgetExtractor.BudgetRange budget,
            OpticalAttributeExtractor.OpticalAttributes attrs
    ) {
        List<ScoredRecommendation> results = new ArrayList<>();
        for (ProductView p : candidates) {
            String descNorm = dictionary.normalizeVietnamese(
                    p.name() + " " + p.description() + " " + String.join(" ", p.features()));

            // Hard verified feature verification (Section 11.2)
            if (attrs.featureNeeds().contains("UV") && !descNorm.contains("uv")) continue;
            if (attrs.featureNeeds().contains("Chống trầy") && !descNorm.contains("chong tray")) continue;

            int score = 0;
            List<String> reasons = new ArrayList<>();

            if ("sunglasses".equals(intent.type()) && "kinh-ram".equals(p.categorySlug())) {
                score += 30;
                reasons.add("thuộc dòng kính râm bảo vệ UV");
            } else if ("bluelight_glasses".equals(intent.type())
                    && ("kinh-chong-anh-sang-xanh".equals(p.categorySlug()) || descNorm.contains("anh sang xanh"))) {
                score += 30;
                reasons.add("có tròng lọc ánh sáng xanh cho màn hình");
            } else if ("prescription_glasses".equals(intent.type())
                    && ("kinh-can".equals(p.categorySlug()) || descNorm.contains("cat trong can"))) {
                score += 25;
                reasons.add("hỗ trợ lắp tròng theo đơn kính cận");
            }

            if ("computer".equals(intent.useCase())
                    && (descNorm.contains("anh sang xanh") || descNorm.contains("may tinh"))) {
                score += 25;
                reasons.add("tối ưu cho làm việc máy tính");
            }
            if ("driving".equals(intent.useCase())
                    && (descNorm.contains("polarized") || descNorm.contains("lai xe") || descNorm.contains("chong loa"))) {
                score += 25;
                reasons.add("chống chói khi lái xe");
            }
            if ("lightweight".equals(attrs.frameWeight()) && p.weightGrams() <= 16) {
                score += 20;
                reasons.add("trọng lượng nhẹ (" + p.weightGrams() + "g)");
            }
            if (attrs.frameStylePreference() != null
                    && dictionary.normalizeVietnamese(p.frameStyle())
                            .equals(dictionary.normalizeVietnamese(attrs.frameStylePreference()))) {
                score += 20;
                reasons.add("kiểu gọng " + p.frameStyle() + " phù hợp");
            }
            if (attrs.materialPreference() != null) {
                score += 15;
                reasons.add("chất liệu " + p.material());
            }
            if (budget.max() != null) {
                reasons.add("trong ngân sách <= " + budget.max().toPlainString() + " VND");
            }
            if (score == 0) score = 5;

            String matchReason = reasons.isEmpty()
                    ? "Phù hợp với tiêu chí tìm kiếm của bạn"
                    : String.join(", ", reasons);
            results.add(new ScoredRecommendation(p, score, matchReason));
        }

        results.sort(Comparator.comparingInt(ScoredRecommendation::score).reversed()
                .thenComparing(r -> r.product().salePrice()));
        return results.stream().limit(4).toList();
    }

    public record ScoredRecommendation(ProductView product, int score, String matchReason) {}
}
