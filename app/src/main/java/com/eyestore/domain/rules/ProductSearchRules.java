package com.eyestore.domain.rules;

import com.eyestore.data.model.ProductDto;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class ProductSearchRules {
    private ProductSearchRules() {}

    public static String normalizeText(String input) {
        if (input == null) return "";
        String decomposed = Normalizer.normalize(input, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        return decomposed
                .replace('đ', 'd')
                .replace('Đ', 'D')
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9\\s]", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    public static List<ProductDto> filterOffline(
            List<ProductDto> source,
            String query,
            String categoryName,
            String brandName,
            String material,
            String frameStyle,
            String color,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            boolean inStockOnly,
            boolean onSaleOnly,
            String sort
    ) {
        if (source == null) return List.of();
        String normQuery = normalizeText(query);
        String normCat = normalizeText(categoryName);
        String normBrand = normalizeText(brandName);
        String normMat = normalizeText(material);
        String normStyle = normalizeText(frameStyle);
        String normColor = normalizeText(color);

        List<ProductDto> out = new ArrayList<>();
        for (ProductDto p : source) {
            if (p == null) continue;
            if (!normQuery.isEmpty()) {
                String hay = normalizeText(
                        safe(p.name) + " " + safe(p.sku) + " " + safe(p.brandName) + " "
                                + safe(p.categoryName) + " " + safe(p.material) + " "
                                + safe(p.frameStyle) + " " + safe(p.color) + " "
                                + safe(p.lensType) + " " + safe(p.description)
                );
                if (!hay.contains(normQuery)) continue;
            }
            if (!normCat.isEmpty() && !normalizeText(p.categoryName).equals(normCat)) continue;
            if (!normBrand.isEmpty() && !normalizeText(p.brandName).equals(normBrand)) continue;
            if (!normMat.isEmpty() && !normalizeText(p.material).contains(normMat)) continue;
            if (!normStyle.isEmpty() && !normalizeText(p.frameStyle).contains(normStyle)) continue;
            if (!normColor.isEmpty() && !normalizeText(p.color).contains(normColor)) continue;
            if (minPrice != null && p.salePrice != null && p.salePrice.compareTo(minPrice) < 0) continue;
            if (maxPrice != null && p.salePrice != null && p.salePrice.compareTo(maxPrice) > 0) continue;
            if (inStockOnly && p.availableQuantity <= 0) continue;
            if (onSaleOnly && (p.salePrice == null || p.originalPrice == null
                    || p.salePrice.compareTo(p.originalPrice) >= 0)) continue;
            out.add(p);
        }

        Comparator<ProductDto> comparator;
        if ("price_asc".equalsIgnoreCase(sort)) {
            comparator = Comparator.comparing(p -> p.salePrice != null ? p.salePrice : BigDecimal.ZERO);
        } else if ("price_desc".equalsIgnoreCase(sort)) {
            comparator = Comparator.<ProductDto, BigDecimal>comparing(
                    p -> p.salePrice != null ? p.salePrice : BigDecimal.ZERO).reversed();
        } else if ("most_viewed".equalsIgnoreCase(sort) || "bestseller".equalsIgnoreCase(sort)) {
            comparator = Comparator.<ProductDto>comparingLong(p -> p.viewCount).reversed();
        } else {
            comparator = Comparator.comparing(p -> safe(p.id), Comparator.reverseOrder());
        }
        out.sort(comparator);
        return out;
    }

    private static String safe(String s) {
        return s != null ? s : "";
    }
}
