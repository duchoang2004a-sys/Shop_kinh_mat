package com.eyestore.consultation;

import org.springframework.stereotype.Component;
import java.text.Normalizer;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

@Component
public class KeywordDictionary {
    private static final Pattern DIACRITICS = Pattern.compile("\\p{InCombiningDiacriticalMarks}+");

    public static final Map<String, List<String>> USE_CASE_KEYWORDS = Map.of(
            "computer", List.of("may tinh", "lap trinh", "van phong", "lam viec", "man hinh", "anh sang xanh"),
            "driving", List.of("lai xe", "di duong", "chong loa"),
            "sunglasses", List.of("di nang", "du lich", "bien"),
            "sport", List.of("the thao", "chay bo", "dap xe"),
            "education", List.of("di hoc", "sinh vien", "hoc tap"),
            "fashion", List.of("thoi trang", "di choi", "chup anh"),
            "office", List.of("di lam", "cong so")
    );

    public String normalizeVietnamese(String input) {
        if (input == null) return "";
        String lower = input.toLowerCase().replace('đ', 'd');
        String decomposed = Normalizer.normalize(lower, Normalizer.Form.NFD);
        return DIACRITICS.matcher(decomposed).replaceAll("").replaceAll("\\s+", " ").trim();
    }
}
