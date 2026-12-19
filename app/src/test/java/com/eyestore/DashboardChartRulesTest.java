package com.eyestore;

import com.eyestore.domain.rules.DashboardChartRules;
import org.junit.Test;

import java.math.BigDecimal;

import static org.junit.Assert.*;

public class DashboardChartRulesTest {

    @Test
    public void formatsCompactVndAccurately() {
        assertEquals("0đ", DashboardChartRules.formatCompactVnd(null));
        assertEquals("500đ", DashboardChartRules.formatCompactVnd(new BigDecimal("500")));
        assertEquals("45k", DashboardChartRules.formatCompactVnd(new BigDecimal("45000")));
        assertEquals("1.5tr", DashboardChartRules.formatCompactVnd(new BigDecimal("1500000")));
        assertEquals("2.5 tỷ", DashboardChartRules.formatCompactVnd(new BigDecimal("2500000000")));
    }

    @Test
    public void classifiesStockSeverityAndProgress() {
        assertEquals(DashboardChartRules.StockTier.OUT_OF_STOCK, DashboardChartRules.classifyStockSeverity(0));
        assertEquals(DashboardChartRules.StockTier.LOW_STOCK, DashboardChartRules.classifyStockSeverity(5));
        assertEquals(DashboardChartRules.StockTier.HEALTHY, DashboardChartRules.classifyStockSeverity(6));

        assertEquals(0, DashboardChartRules.calculateStockProgress(0, 10));
        assertEquals(50, DashboardChartRules.calculateStockProgress(10, 20));
        assertEquals(25, DashboardChartRules.calculateSlicePercent(1, 4));
        assertEquals(0, DashboardChartRules.calculateSlicePercent(1, 0));
    }
}
