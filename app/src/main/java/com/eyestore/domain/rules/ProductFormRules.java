package com.eyestore.domain.rules;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class ProductFormRules {
    private ProductFormRules() {}

    public static int computeDiscountPercent(BigDecimal originalPrice, BigDecimal salePrice) {
        if (originalPrice == null || salePrice == null) return 0;
        if (originalPrice.compareTo(BigDecimal.ZERO) <= 0) return 0;
        if (salePrice.compareTo(originalPrice) >= 0) return 0;
        BigDecimal diff = originalPrice.subtract(salePrice);
        return diff.multiply(BigDecimal.valueOf(100))
                .divide(originalPrice, 0, RoundingMode.HALF_UP)
                .intValue();
    }

    public static String validateProductInput(
            String sku,
            String name,
            BigDecimal originalPrice,
            BigDecimal salePrice,
            int stockOnHand,
            int reservedQuantity,
            boolean isEdit,
            int weightGrams,
            String lensType
    ) {
        if (sku == null || sku.trim().isEmpty()) {
            return "Mã SKU không được để trống.";
        }
        if (name == null || name.trim().isEmpty()) {
            return "Tên sản phẩm không được để trống.";
        }
        if (originalPrice == null || originalPrice.compareTo(BigDecimal.ZERO) <= 0) {
            return "Giá gốc phải lớn hơn 0.";
        }
        if (salePrice == null || salePrice.compareTo(BigDecimal.ZERO) <= 0) {
            return "Giá bán phải lớn hơn 0.";
        }
        if (salePrice.compareTo(originalPrice) > 0) {
            return "Giá bán không được lớn hơn giá gốc.";
        }
        if (stockOnHand < 0) {
            return "Số lượng tồn kho không được âm.";
        }
        if (isEdit && stockOnHand < reservedQuantity) {
            return "Tồn kho mới (" + stockOnHand + ") không được nhỏ hơn số lượng đang giữ chỗ (" + reservedQuantity + ").";
        }
        if (weightGrams <= 0) {
            return "Trọng lượng gọng kính (gram) phải lớn hơn 0.";
        }
        if (lensType == null || lensType.trim().isEmpty()) {
            return "Loại tròng kính không được để trống.";
        }
        return null;
    }

    public static List<String> parseCommaOrLineList(String raw) {
        Set<String> unique = new LinkedHashSet<>();
        if (raw != null && !raw.trim().isEmpty()) {
            String[] parts = raw.split("[,\\n;]+");
            for (String p : parts) {
                String trimmed = p.trim();
                if (!trimmed.isEmpty()) {
                    unique.add(trimmed);
                }
            }
        }
        return new ArrayList<>(unique);
    }

    public static List<String> buildImageList(String primaryUrl, String galleryRaw, String fallbackAsset) {
        Set<String> urls = new LinkedHashSet<>();
        if (primaryUrl != null && !primaryUrl.trim().isEmpty()) {
            urls.add(primaryUrl.trim());
        }
        for (String extra : parseCommaOrLineList(galleryRaw)) {
            urls.add(extra);
        }
        if (urls.isEmpty() && fallbackAsset != null && !fallbackAsset.trim().isEmpty()) {
            urls.add(fallbackAsset.trim());
        }
        return new ArrayList<>(urls);
    }

    public static String formatCompactSpecs(
            String material,
            String frameStyle,
            String color,
            int weightGrams,
            int stockOnHand
    ) {
        List<String> parts = new ArrayList<>();
        if (material != null && !material.trim().isEmpty()) parts.add(material.trim());
        if (frameStyle != null && !frameStyle.trim().isEmpty()) parts.add(frameStyle.trim());
        if (color != null && !color.trim().isEmpty()) parts.add(color.trim());
        if (weightGrams > 0) parts.add(weightGrams + "g");
        if (stockOnHand >= 0) parts.add("Tồn: " + stockOnHand);
        return parts.isEmpty() ? "Chưa nhập thông số kỹ thuật" : String.join(" • ", parts);
    }

    public static String formatFileSizeLabel(long bytes) {
        if (bytes <= 0) return "";
        if (bytes < 1024) return bytes + " B";
        long kb = Math.max(1, bytes / 1024);
        if (kb < 1024) return kb + " KB";
        double mb = bytes / (1024.0 * 1024.0);
        return String.format(java.util.Locale.US, "%.1f MB", mb);
    }
}
