package com.eyestore.consultation;

import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.util.List;

@Component
public class ChatResponseBuilder {
    public static final String MEDICAL_DISCLAIMER =
            "Lưu ý chuyên môn: EyeStore chỉ gợi ý gọng và tròng kính dựa trên thông số bạn cung cấp, " +
                    "không thay thế việc đo khám thị lực hoặc chẩn đoán từ bác sĩ/kỹ thuật viên khúc xạ.";

    public ConsultationResult buildFollowUp(AnalysisSnapshot analysis) {
        return new ConsultationResult(
                analysis,
                "Mình chưa nhận đủ thông tin để lọc đúng mẫu kính cho bạn. " +
                        "Bạn có thể cho biết thêm: mục đích sử dụng (máy tính, đi nắng, đeo cận), " +
                        "chất liệu yêu thích (Titanium, Acetate) và khoảng ngân sách (ví dụ: dưới 1 triệu)?",
                List.of(
                        "Tôi bị cận và hay dùng máy tính, ngân sách dưới 1 triệu",
                        "Tôi muốn gọng Titanium siêu nhẹ",
                        "Tôi tìm kính râm chống tia UV đi nắng"
                ),
                List.of()
        );
    }

    public ConsultationResult buildNoMatches(AnalysisSnapshot analysis) {
        return new ConsultationResult(
                analysis,
                "Hiện chưa có mẫu kính còn hàng khớp hoàn toàn với tất cả điều kiện bạn yêu cầu. " +
                        "Bạn có thể nới rộng ngân sách hoặc đổi chất liệu gọng để xem thêm lựa chọn phù hợp nhé.",
                List.of(
                        "Xem kính gọng Titanium trong tầm giá 1-2 triệu",
                        "Xem các mẫu kính đang giảm giá hôm nay"
                ),
                List.of()
        );
    }

    public ConsultationResult buildSuccess(AnalysisSnapshot analysis,
                                          List<RecommendationRuleEngine.ScoredRecommendation> recs) {
        String diopterNote = analysis.myopiaDiopter() != null
                ? " Với thông số độ cận " + Math.abs(analysis.myopiaDiopter()) +
                " độ bạn cung cấp, vui lòng chọn tùy chọn cắt tròng cận hoặc mang theo đơn đo mắt chính xác khi đặt hàng."
                : "";
        return new ConsultationResult(
                analysis,
                "Dựa trên nhu cầu của bạn, EyeStore gợi ý " + recs.size() + " mẫu kính phù hợp nhất bên dưới." + diopterNote,
                List.of(
                        "Tôi muốn lọc thêm theo giá dưới 1 triệu",
                        "Gợi ý kính râm chống tia UV đi nắng"
                ),
                recs
        );
    }

    public record AnalysisSnapshot(
            String type,
            Double myopiaDiopter,
            String useCase,
            String frameWeight,
            String materialPreference,
            String frameStylePreference,
            String colorPreference,
            BigDecimal budgetMin,
            BigDecimal budgetMax,
            List<String> featureNeeds,
            boolean needsFollowUp,
            double confidence,
            String medicalDisclaimer
    ) {}

    public record ConsultationResult(
            AnalysisSnapshot analysis,
            String reply,
            List<String> followUpQuestions,
            List<RecommendationRuleEngine.ScoredRecommendation> recommendations
    ) {}
}
