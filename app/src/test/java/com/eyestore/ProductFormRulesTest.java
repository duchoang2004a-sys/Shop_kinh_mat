package com.eyestore;

import com.eyestore.domain.rules.ProductFormRules;
import org.junit.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.Assert.*;

public class ProductFormRulesTest {

    @Test
    public void computesDiscountAndRejectsInvalidPricingOrReservedViolation() {
        assertEquals(25, ProductFormRules.computeDiscountPercent(
                BigDecimal.valueOf(2000000), BigDecimal.valueOf(1500000)));
        assertEquals(0, ProductFormRules.computeDiscountPercent(
                BigDecimal.valueOf(1000000), BigDecimal.valueOf(1200000)));

        assertNotNull(ProductFormRules.validateProductInput(
                "SKU-1", "Glass", BigDecimal.valueOf(1000), BigDecimal.valueOf(1200),
                10, 0, false, 15, "Blue Light"));

        // Edit stock below reservedQuantity must fail
        String reservedErr = ProductFormRules.validateProductInput(
                "SKU-1", "Glass", BigDecimal.valueOf(1200), BigDecimal.valueOf(1000),
                2, 5, true, 15, "Blue Light");
        assertNotNull(reservedErr);

        assertNull(ProductFormRules.validateProductInput(
                "SKU-1", "Glass", BigDecimal.valueOf(1200), BigDecimal.valueOf(1000),
                8, 5, true, 15, "Blue Light"));
    }

    @Test
    public void buildsDeduplicatedImagesAndFeatures() {
        List<String> imgs = ProductFormRules.buildImageList(
                "/assets/images/a.jpg",
                "/assets/images/b.jpg, /assets/images/a.jpg, /assets/images/c.jpg",
                "/assets/images/fallback.jpg"
        );
        assertEquals(3, imgs.size());
        assertEquals("/assets/images/a.jpg", imgs.get(0));

        List<String> feats = ProductFormRules.parseCommaOrLineList("Siêu nhẹ, Chống ánh sáng xanh, Siêu nhẹ");
        assertEquals(2, feats.size());
    }

    @Test
    public void formatsCompactSpecsAndFileSizeLabels() {
        String specs = ProductFormRules.formatCompactSpecs("Titanium", "Tròn", "Đen", 14, 10);
        assertEquals("Titanium • Tròn • Đen • 14g • Tồn: 10", specs);
        assertEquals("240 KB", ProductFormRules.formatFileSizeLabel(240 * 1024L));
        assertEquals("1.5 MB", ProductFormRules.formatFileSizeLabel((long) (1.5 * 1024 * 1024)));
    }
}
