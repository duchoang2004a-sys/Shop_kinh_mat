package com.eyestore.consultation;

import org.springframework.stereotype.Component;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class IntentRecognizer {
    private static final Pattern DIOPTER_PATTERN =
            Pattern.compile("can\\s*(-?\\d+(?:[.,]\\d+)?)\\s*(?:do|dp|diop)?");

    public IntentResult recognize(String normalized) {
        String type = null;
        if (normalized.contains("kinh ram") || normalized.contains("kinh mat") || normalized.contains("di nang")) {
            type = "sunglasses";
        } else if (normalized.contains("may tinh") || normalized.contains("anh sang xanh")) {
            type = "bluelight_glasses";
        } else if (normalized.contains("kinh can") || normalized.contains("bi can") || normalized.matches(".*\\bcan\\b.*")) {
            type = "prescription_glasses";
        } else if (normalized.contains("thoi trang")) {
            type = "fashion_glasses";
        }

        String useCase = null;
        for (Map.Entry<String, java.util.List<String>> entry : KeywordDictionary.USE_CASE_KEYWORDS.entrySet()) {
            if (entry.getValue().stream().anyMatch(normalized::contains)) {
                useCase = entry.getKey();
                break;
            }
        }

        Double myopiaDiopter = null;
        Matcher matcher = DIOPTER_PATTERN.matcher(normalized);
        if (matcher.find()) {
            double val = Double.parseDouble(matcher.group(1).replace(',', '.'));
            if (val > 0 && val <= 20) {
                myopiaDiopter = -Math.abs(val);
            } else if (val < 0) {
                myopiaDiopter = val;
            }
        }

        if (myopiaDiopter != null && type == null) {
            type = "prescription_glasses";
        }

        return new IntentResult(type, useCase, myopiaDiopter);
    }

    public record IntentResult(String type, String useCase, Double myopiaDiopter) {}
}
