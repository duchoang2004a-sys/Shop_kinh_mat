package com.eyestore;

import com.eyestore.data.model.ProductDto;
import com.eyestore.domain.rules.ProductSearchRules;
import org.junit.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.Assert.*;

public class ProductSearchRulesTest {

    @Test
    public void normalizesVietnameseAccentsAndSpecialCharacters() {
        assertEquals("gong kinh doi moi", ProductSearchRules.normalizeText("Gọng Kính Đồi Mồi!"));
        assertEquals("ray ban aviator titan", ProductSearchRules.normalizeText("Ray-Ban Aviator Titan"));
        assertEquals("", ProductSearchRules.normalizeText(null));
    }

    @Test
    public void filtersOfflineAcrossAttributesPriceAndSort() {
        ProductDto p1 = product("P1", "Gọng Titan Siêu Nhẹ", "Titan", "Titanium", "Tròn", "Đen", 1200000, 1500000, 8, 40);
        ProductDto p2 = product("P2", "Kính Mát Aviator", "RaySun", "Hợp kim", "Phi công", "Vàng", 2500000, 2500000, 0, 90);
        ProductDto p3 = product("P3", "Gọng Acetate Đồi Mồi", "Nordic", "Acetate", "Vuông", "Nâu", 850000, 1100000, 3, 25);

        List<ProductDto> all = List.of(p1, p2, p3);

        // Unaccented search
        List<ProductDto> titanRes = ProductSearchRules.filterOffline(
                all, "gong titan", null, null, null, null, null, null, null, false, false, "newest");
        assertEquals(1, titanRes.size());
        assertEquals("P1", titanRes.get(0).id);

        // In-stock + On-sale + Price asc
        List<ProductDto> promoStock = ProductSearchRules.filterOffline(
                all, null, null, null, null, null, null,
                new BigDecimal("800000"), new BigDecimal("1500000"),
                true, true, "price_asc");
        assertEquals(2, promoStock.size());
        assertEquals("P3", promoStock.get(0).id);
        assertEquals("P1", promoStock.get(1).id);

        // Sort bestseller (highest viewCount)
        List<ProductDto> best = ProductSearchRules.filterOffline(
                all, null, null, null, null, null, null, null, null, false, false, "bestseller");
        assertEquals("P2", best.get(0).id);
    }

    private ProductDto product(String id, String name, String brand, String material,
                               String style, String color, long sale, long orig, int avail, long views) {
        ProductDto p = new ProductDto();
        p.id = id;
        p.sku = "SKU-" + id;
        p.name = name;
        p.brandName = brand;
        p.categoryName = "Gọng kính";
        p.material = material;
        p.frameStyle = style;
        p.color = color;
        p.salePrice = BigDecimal.valueOf(sale);
        p.originalPrice = BigDecimal.valueOf(orig);
        p.availableQuantity = avail;
        p.viewCount = views;
        p.status = "ACTIVE";
        return p;
    }
}
