package com.eyestore.domain.rules;

import com.eyestore.data.model.ProductDto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class CompareManager {
    public static final int MAX_COMPARE_ITEMS = 3;

    public enum AddStatus {
        ADDED,
        ALREADY_PRESENT,
        FULL_NEEDS_REPLACE,
        INVALID
    }

    public static class AddResult {
        public final AddStatus status;
        public final String message;

        public AddResult(AddStatus status, String message) {
            this.status = status;
            this.message = message;
        }
    }

    public static class ComparisonRow {
        public final String label;
        public final List<String> values;

        public ComparisonRow(String label, List<String> values) {
            this.label = label;
            this.values = values;
        }
    }

    private final List<ProductDto> items = new ArrayList<>();

    public void setItems(List<ProductDto> initial) {
        items.clear();
        if (initial != null) {
            for (ProductDto p : initial) {
                if (items.size() >= MAX_COMPARE_ITEMS) break;
                if (p != null && p.id != null && !contains(p.id)) {
                    items.add(p);
                }
            }
        }
    }

    public List<ProductDto> getItems() {
        return new ArrayList<>(items);
    }

    public int count() {
        return items.size();
    }

    public boolean contains(String productId) {
        if (productId == null) return false;
        for (ProductDto p : items) {
            if (productId.equals(p.id)) return true;
        }
        return false;
    }

    public AddResult tryAdd(ProductDto product) {
        if (product == null || product.id == null || product.id.isBlank()) {
            return new AddResult(AddStatus.INVALID, "Sản phẩm không hợp lệ.");
        }
        if ("INACTIVE".equalsIgnoreCase(product.status)) {
            return new AddResult(AddStatus.INVALID, "Sản phẩm này đã ngừng kinh doanh.");
        }
        if (contains(product.id)) {
            return new AddResult(AddStatus.ALREADY_PRESENT, "Sản phẩm đã có trong danh sách so sánh.");
        }
        if (items.size() >= MAX_COMPARE_ITEMS) {
            return new AddResult(AddStatus.FULL_NEEDS_REPLACE,
                    "Chỉ có thể so sánh tối đa 3 sản phẩm. Vui lòng chọn sản phẩm cần thay thế.");
        }
        items.add(product);
        return new AddResult(AddStatus.ADDED, "Đã thêm vào so sánh (" + items.size() + "/" + MAX_COMPARE_ITEMS + ").");
    }

    public boolean replaceAt(int index, ProductDto replacement) {
        if (replacement == null || replacement.id == null || index < 0 || index >= items.size()) {
            return false;
        }
        if (contains(replacement.id)) return false;
        items.set(index, replacement);
        return true;
    }

    public boolean removeById(String productId) {
        return items.removeIf(p -> p.id != null && p.id.equals(productId));
    }

    public void clear() {
        items.clear();
    }

    public static List<String> findInactiveProductIds(List<ProductDto> products) {
        List<String> inactive = new ArrayList<>();
        if (products == null) return inactive;
        for (ProductDto p : products) {
            if (p != null && p.id != null && "INACTIVE".equalsIgnoreCase(p.status)) {
                inactive.add(p.id);
            }
        }
        return inactive;
    }

    public static List<ComparisonRow> buildComparisonRows(List<ProductDto> selected) {
        List<ComparisonRow> rows = new ArrayList<>();
        if (selected == null || selected.isEmpty()) return rows;

        rows.add(row("Giá bán", selected, p -> formatPrice(p.salePrice)));
        rows.add(row("Thương hiệu", selected, p -> dash(p.brandName)));
        rows.add(row("Danh mục", selected, p -> dash(p.categoryName)));
        rows.add(row("Kiểu gọng", selected, p -> dash(p.frameStyle)));
        rows.add(row("Chất liệu", selected, p -> dash(p.material)));
        rows.add(row("Màu sắc", selected, p -> dash(p.color)));
        rows.add(row("Kích thước", selected, p -> dash(p.frameSize)));
        rows.add(row("Trọng lượng", selected, p -> p.weightGrams > 0 ? p.weightGrams + " g" : "-"));
        rows.add(row("Loại tròng", selected, p -> dash(p.lensType)));
        rows.add(row("Tồn kho", selected, p -> {
            if ("INACTIVE".equalsIgnoreCase(p.status)) return "Ngừng kinh doanh";
            if (p.availableQuantity <= 0) return "Hết hàng";
            if (p.availableQuantity <= 5) return "Sắp hết (" + p.availableQuantity + ")";
            return "Còn " + p.availableQuantity + " sp";
        }));
        return rows;
    }

    private interface ValueExtractor {
        String get(ProductDto p);
    }

    private static ComparisonRow row(String label, List<ProductDto> selected, ValueExtractor fn) {
        List<String> vals = new ArrayList<>(selected.size());
        for (ProductDto p : selected) vals.add(fn.get(p));
        return new ComparisonRow(label, vals);
    }

    private static String dash(String s) {
        return (s != null && !s.isBlank()) ? s : "-";
    }

    private static String formatPrice(BigDecimal price) {
        if (price == null) return "-";
        long v = price.longValue();
        return String.format(java.util.Locale.US, "%,d đ", v).replace(',', '.');
    }
}
