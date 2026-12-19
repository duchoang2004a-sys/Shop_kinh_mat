package com.eyestore.domain.rules;

import java.math.BigDecimal;
import java.util.Locale;

public final class DashboardChartRules {
    private DashboardChartRules() {}

    public enum StockTier {
        OUT_OF_STOCK,
        LOW_STOCK,
        HEALTHY
    }

    public static String formatCompactVnd(BigDecimal amount) {
        if (amount == null) return "0đ";
        double val = amount.doubleValue();
        if (val >= 1_000_000_000d) {
            return String.format(Locale.US, "%.1f tỷ", val / 1_000_000_000d);
        }
        if (val >= 1_000_000d) {
            return String.format(Locale.US, "%.1ftr", val / 1_000_000d);
        }
        if (val >= 1_000d) {
            return String.format(Locale.US, "%.0fk", val / 1_000d);
        }
        return String.format(Locale.US, "%.0fđ", val);
    }

    public static StockTier classifyStockSeverity(int availableQuantity) {
        if (availableQuantity <= 0) return StockTier.OUT_OF_STOCK;
        if (availableQuantity <= 5) return StockTier.LOW_STOCK;
        return StockTier.HEALTHY;
    }

    public static int calculateStockProgress(int availableQuantity, int stockOnHand) {
        int safeAvail = Math.max(0, availableQuantity);
        int denom = Math.max(20, Math.max(safeAvail, stockOnHand));
        return Math.min(100, Math.max(0, Math.round(safeAvail * 100f / denom)));
    }

    public static int calculateSlicePercent(long count, long total) {
        if (total <= 0 || count <= 0) return 0;
        return (int) Math.round(count * 100.0 / total);
    }
}
