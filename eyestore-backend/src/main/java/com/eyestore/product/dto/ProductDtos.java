package com.eyestore.product.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;

public final class ProductDtos {
    private ProductDtos() {}

    public record ProductFilterRequest(
            String q,
            String categoryId,
            String brandId,
            String material,
            String frameStyle,
            String color,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Boolean inStockOnly,
            Boolean onSaleOnly,
            Boolean deepDiscountToday,
            String sort,
            boolean includeInactive,
            int page,
            int pageSize,
            String statusFilter
    ) {
        public ProductFilterRequest(
                String q, String categoryId, String brandId, String material,
                String frameStyle, String color, BigDecimal minPrice, BigDecimal maxPrice,
                Boolean inStockOnly, Boolean onSaleOnly, Boolean deepDiscountToday,
                String sort, boolean includeInactive, int page, int pageSize
        ) {
            this(q, categoryId, brandId, material, frameStyle, color, minPrice, maxPrice,
                    inStockOnly, onSaleOnly, deepDiscountToday, sort, includeInactive, page, pageSize, null);
        }
    }

    public record UpsertProductRequest(
            @NotBlank(message = "Tên sản phẩm không được trống.") String name,
            @NotBlank(message = "SKU không được trống.") String sku,
            @NotBlank(message = "Thương hiệu không được trống.") String brandId,
            @NotBlank(message = "Danh mục không được trống.") String categoryId,
            @NotNull @DecimalMin(value = "1.0", message = "Giá gốc phải lớn hơn 0.") BigDecimal originalPrice,
            @NotNull @DecimalMin(value = "1.0", message = "Giá bán phải lớn hơn 0.") BigDecimal salePrice,
            @Min(value = 0, message = "Số lượng tồn kho không được âm.") int stockOnHand,
            @NotBlank(message = "Mô tả sản phẩm không được trống.") String description,
            @NotBlank(message = "Chất liệu không được trống.") String material,
            @NotBlank(message = "Kiểu dáng gọng không được trống.") String frameStyle,
            @NotBlank(message = "Màu sắc không được trống.") String color,
            @NotBlank(message = "Kích thước gọng không được trống.") String frameSize,
            int weightGrams,
            @NotBlank(message = "Loại tròng kính không được trống.") String lensType,
            String status,
            String highlightBadge,
            String currency,
            List<String> features,
            List<String> images
    ) {}

    public record ClassifyProductRequest(
            String name,
            String description,
            String material,
            String frameStyle,
            String color,
            String lensType,
            BigDecimal originalPrice,
            BigDecimal salePrice,
            List<String> features
    ) {}

    public record ProductClassificationSuggestion(
            String suggestedCategoryId,
            String suggestedCategoryName,
            int categoryConfidence,
            String categoryReason,
            String suggestedBrandId,
            String suggestedBrandName,
            int brandConfidence,
            String brandReason,
            String suggestedMaterial,
            String suggestedFrameStyle,
            String suggestedColor,
            String suggestedLensType,
            String suggestedHighlightBadge,
            String suggestedPriceSegment,
            List<String> suggestedFeatures,
            int overallConfidence,
            boolean needsManualReview,
            List<String> reasons
    ) {}

    public record UpsertCategoryRequest(
            @NotBlank(message = "Slug danh mục không được trống.") String slug,
            @NotBlank(message = "Tên danh mục không được trống.") String name
    ) {}

    public record UpsertBrandRequest(
            @NotBlank(message = "Tên thương hiệu không được trống.") String name,
            String originCountry
    ) {}

    public record ProductView(
            String id,
            String sku,
            String name,
            String brandId,
            String brandName,
            String categoryId,
            String categoryName,
            String categorySlug,
            BigDecimal originalPrice,
            BigDecimal salePrice,
            int discountPercent,
            String currency,
            String description,
            String material,
            String frameStyle,
            String color,
            String frameSize,
            int weightGrams,
            String lensType,
            String highlightBadge,
            long viewCount,
            int stockOnHand,
            int reservedQuantity,
            int availableQuantity,
            String status,
            boolean deepDiscountToday,
            List<String> features,
            List<String> images
    ) {}

    public record PagedProducts(List<ProductView> items, int total, int page, int pageSize) {}
}
