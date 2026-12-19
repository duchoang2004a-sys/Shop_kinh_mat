package com.eyestore.consultation;

import com.eyestore.common.ApiResponse;
import com.eyestore.product.dto.ProductDtos.ProductView;
import com.eyestore.security.UserPrincipal;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/consultation")
public class ConsultationController {
    private final KeywordDictionary dictionary;
    private final IntentRecognizer intentRecognizer;
    private final BudgetExtractor budgetExtractor;
    private final OpticalAttributeExtractor attributeExtractor;
    private final ProductFilterService productFilterService;
    private final RecommendationRuleEngine ruleEngine;
    private final ChatResponseBuilder responseBuilder;
    private final ConsultationSessionRepository sessionRepository;
    private final ObjectMapper objectMapper;

    public ConsultationController(
            KeywordDictionary dictionary,
            IntentRecognizer intentRecognizer,
            BudgetExtractor budgetExtractor,
            OpticalAttributeExtractor attributeExtractor,
            ProductFilterService productFilterService,
            RecommendationRuleEngine ruleEngine,
            ChatResponseBuilder responseBuilder,
            ConsultationSessionRepository sessionRepository,
            ObjectMapper objectMapper
    ) {
        this.dictionary = dictionary;
        this.intentRecognizer = intentRecognizer;
        this.budgetExtractor = budgetExtractor;
        this.attributeExtractor = attributeExtractor;
        this.productFilterService = productFilterService;
        this.ruleEngine = ruleEngine;
        this.responseBuilder = responseBuilder;
        this.sessionRepository = sessionRepository;
        this.objectMapper = objectMapper;
    }

    @PostMapping({"/analyze", "/recommendations"})
    public ApiResponse<ChatResponseBuilder.ConsultationResult> analyze(
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal principal
    ) throws Exception {
        String rawQuery = body.getOrDefault("query", "");
        String normalized = dictionary.normalizeVietnamese(rawQuery);
        IntentRecognizer.IntentResult intent = intentRecognizer.recognize(normalized);
        BudgetExtractor.BudgetRange budget = budgetExtractor.extract(normalized);
        OpticalAttributeExtractor.OpticalAttributes attrs = attributeExtractor.extract(normalized);

        int signals = 0;
        if (intent.type() != null) signals++;
        if (intent.useCase() != null) signals++;
        if (intent.myopiaDiopter() != null) signals++;
        if (budget.min() != null) signals++;
        if (budget.max() != null) signals++;
        if (attrs.materialPreference() != null) signals++;
        if (attrs.frameStylePreference() != null) signals++;
        if (attrs.colorPreference() != null) signals++;
        if (attrs.frameWeight() != null) signals++;
        if (!attrs.featureNeeds().isEmpty()) signals++;

        boolean needsFollowUp = signals == 0 || normalized.length() < 4;
        double confidence = signals >= 3 ? 0.95 : signals >= 1 ? 0.8 : 0.3;

        ChatResponseBuilder.AnalysisSnapshot snapshot = new ChatResponseBuilder.AnalysisSnapshot(
                intent.type(), intent.myopiaDiopter(), intent.useCase(),
                attrs.frameWeight(), attrs.materialPreference(), attrs.frameStylePreference(),
                attrs.colorPreference(), budget.min(), budget.max(), attrs.featureNeeds(),
                needsFollowUp, confidence, ChatResponseBuilder.MEDICAL_DISCLAIMER
        );

        if (needsFollowUp) {
            return ApiResponse.ok(responseBuilder.buildFollowUp(snapshot));
        }

        List<ProductView> candidates = productFilterService.fetchCandidateProducts(
                budget.min(), budget.max(), attrs.materialPreference(), attrs.colorPreference(),
                attrs.featureNeeds().contains("ON_SALE")
        );
        List<RecommendationRuleEngine.ScoredRecommendation> recs =
                ruleEngine.rank(candidates, intent, budget, attrs);

        ConsultationSession session = new ConsultationSession();
        session.setId(UUID.randomUUID().toString());
        session.setUserId(principal != null ? principal.getUserId() : null);
        session.setQueryText(rawQuery);
        session.setExtractedJson(objectMapper.writeValueAsString(snapshot));
        session.setRecommendedProductIds(objectMapper.writeValueAsString(
                recs.stream().map(r -> r.product().id()).toList()));
        sessionRepository.save(session);

        if (recs.isEmpty()) {
            return ApiResponse.ok(responseBuilder.buildNoMatches(snapshot));
        }
        return ApiResponse.ok(responseBuilder.buildSuccess(snapshot, recs));
    }
}
