package com.eyestore.consultation;

import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class BudgetExtractor {
    private static final Pattern UNDER_PATTERN =
            Pattern.compile("(?:duoi|toi da|khong qua|tam|<)\\s*(\\d+(?:[.,]\\d+)?)\\s*(k|nghin|trieu|tr)?");
    private static final Pattern RANGE_PATTERN =
            Pattern.compile("(\\d+(?:[.,]\\d+)?)\\s*(?:-|den|toi)\\s*(\\d+(?:[.,]\\d+)?)\\s*(trieu|tr|k)?");

    public BudgetRange extract(String normalized) {
        Matcher under = UNDER_PATTERN.matcher(normalized);
        if (under.find()) {
            double num = Double.parseDouble(under.group(1).replace(',', '.'));
            String unit = under.group(2) != null ? under.group(2) : "";
            long amount = unit.startsWith("tr") ? Math.round(num * 1_000_000)
                    : ("k".equals(unit) || "nghin".equals(unit)) ? Math.round(num * 1_000)
                    : num < 50 ? Math.round(num * 1_000_000) : Math.round(num);
            return new BudgetRange(null, BigDecimal.valueOf(amount));
        }

        Matcher range = RANGE_PATTERN.matcher(normalized);
        if (range.find()) {
            double a = Double.parseDouble(range.group(1).replace(',', '.'));
            double b = Double.parseDouble(range.group(2).replace(',', '.'));
            String unit = range.group(3) != null ? range.group(3) : "";
            long mult = unit.startsWith("tr") ? 1_000_000L
                    : "k".equals(unit) ? 1_000L
                    : b < 50 ? 1_000_000L : 1L;
            return new BudgetRange(BigDecimal.valueOf(Math.round(a * mult)), BigDecimal.valueOf(Math.round(b * mult)));
        }

        if (normalized.contains("gia re") || normalized.contains("gia thap") || normalized.contains("tiet kiem")) {
            return new BudgetRange(null, BigDecimal.valueOf(1_000_000));
        }
        if (normalized.contains("tren 5 trieu")) {
            return new BudgetRange(BigDecimal.valueOf(5_000_000), null);
        }
        return new BudgetRange(null, null);
    }

    public record BudgetRange(BigDecimal min, BigDecimal max) {}
}
