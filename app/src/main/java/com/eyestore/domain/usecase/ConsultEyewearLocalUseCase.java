package com.eyestore.domain.usecase;

import com.eyestore.data.model.ConsultationDto;
import com.eyestore.data.model.ProductDto;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ConsultEyewearLocalUseCase {
    private static final Pattern BUDGET_UNDER = Pattern.compile("(?:duoi|<=|toi da)\\s*(\\d+(?:[.,]\\d+)?)\\s*(trieu|tr|k)?");
    private static final Pattern DIOPTER = Pattern.compile("(?:can|-)?\\s*(\\d+(?:[.,]\\d+)?)\\s*(?:diop|do)");

    public ConsultationDto analyzeOffline(String rawQuery, List<ProductDto> cachedCatalog) {
        String normalized = normalize(rawQuery);
        ConsultationDto result = new ConsultationDto();
        ConsultationDto.Analysis analysis = new ConsultationDto.Analysis();
        analysis.medicalDisclaimer = "Lưu ý chuyên môn: Gợi ý chỉ mang tính tham khảo chọn gọng/tròng kính, không thay thế đo khám khúc xạ.";

        boolean blueLight = normalized.contains("may tinh") || normalized.contains("anh sang xanh");
        boolean sunglasses = normalized.contains("di nang") || normalized.contains("kinh ram") || normalized.contains("chong uv");
        boolean myopia = normalized.contains("can") || normalized.contains("do");

        if (blueLight) analysis.useCase = "COMPUTER_BLUE_LIGHT";
        else if (sunglasses) analysis.useCase = "OUTDOOR_UV";
        if (myopia) analysis.type = "MYOPIA";
        else if (sunglasses) analysis.type = "SUNGLASSES";
        else if (blueLight) analysis.type = "BLUE_LIGHT";

        if (normalized.contains("titanium") || normalized.contains("titan")) analysis.materialPreference = "Titanium";
        else if (normalized.contains("acetate")) analysis.materialPreference = "Acetate";
        else if (normalized.contains("tr90")) analysis.materialPreference = "TR90";

        if (normalized.contains("nhe")) analysis.frameWeight = "LIGHTWEIGHT";

        Matcher bm = BUDGET_UNDER.matcher(normalized);
        if (bm.find()) {
            double v = Double.parseDouble(bm.group(1).replace(',', '.'));
            String unit = bm.group(2);
            if ("trieu".equals(unit) || "tr".equals(unit) || v < 50) v *= 1_000_000;
            else if ("k".equals(unit)) v *= 1_000;
            analysis.budgetMax = BigDecimal.valueOf(Math.round(v));
        }

        Matcher dm = DIOPTER.matcher(normalized);
        if (dm.find()) {
            analysis.myopiaDiopter = -Double.parseDouble(dm.group(1).replace(',', '.'));
        }

        boolean hasSignals = analysis.type != null || analysis.useCase != null
                || analysis.materialPreference != null || analysis.budgetMax != null || analysis.frameWeight != null;
        analysis.needsFollowUp = !hasSignals || normalized.length() < 4;
        analysis.confidence = hasSignals ? 0.85 : 0.3;
        result.analysis = analysis;

        if (analysis.needsFollowUp) {
            result.reply = "Chế độ ngoại tuyến: Bạn vui lòng cho biết mục đích sử dụng (máy tính, đi nắng, cận), chất liệu hoặc ngân sách (ví dụ: dưới 1 triệu).";
            result.followUpQuestions = List.of("Tôi bị cận và hay dùng máy tính, ngân sách dưới 1 triệu");
            result.recommendations = List.of();
            return result;
        }

        List<ConsultationDto.Recommendation> recs = new ArrayList<>();
        if (cachedCatalog != null) {
            for (ProductDto p : cachedCatalog) {
                if (p.availableQuantity <= 0) continue;
                if (analysis.budgetMax != null && p.salePrice != null && p.salePrice.compareTo(analysis.budgetMax) > 0) continue;
                int score = 20;
                List<String> reasons = new ArrayList<>();
                if (analysis.materialPreference != null && p.material != null
                        && p.material.toLowerCase(Locale.ROOT).contains(analysis.materialPreference.toLowerCase(Locale.ROOT))) {
                    score += 30;
                    reasons.add("Chất liệu " + p.material);
                }
                if (analysis.frameWeight != null && p.weightGrams > 0 && p.weightGrams <= 18) {
                    score += 20;
                    reasons.add("Trọng lượng nhẹ " + p.weightGrams + "g");
                }
                if (analysis.budgetMax != null) {
                    score += 15;
                    reasons.add("Nằm trong ngân sách");
                }
                ConsultationDto.Recommendation r = new ConsultationDto.Recommendation();
                r.product = p;
                r.score = score;
                r.matchReason = reasons.isEmpty() ? "Phù hợp từ danh mục lưu tạm" : String.join(" • ", reasons);
                recs.add(r);
            }
        }
        recs.sort(Comparator.comparingInt((ConsultationDto.Recommendation r) -> r.score).reversed());
        if (recs.size() > 5) recs = new ArrayList<>(recs.subList(0, 5));

        result.recommendations = recs;
        result.followUpQuestions = List.of();
        result.reply = recs.isEmpty()
                ? "Chưa tìm thấy mẫu kính còn hàng khớp hoàn toàn trong dữ liệu lưu tạm."
                : "Gợi ý ngoại tuyến tìm thấy " + recs.size() + " mẫu kính phù hợp nhất cho bạn:";
        return result;
    }

    private String normalize(String input) {
        if (input == null) return "";
        String noAccent = Normalizer.normalize(input, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replace('đ', 'd')
                .replace('Đ', 'D');
        return noAccent.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
    }
}
