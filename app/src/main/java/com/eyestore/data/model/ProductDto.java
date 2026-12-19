package com.eyestore.data.model;

import java.math.BigDecimal;
import java.util.List;

public class ProductDto {
    public String id;
    public String sku;
    public String name;
    public String brandId;
    public String brandName;
    public String categoryId;
    public String categoryName;
    public String categorySlug;
    public BigDecimal originalPrice;
    public BigDecimal salePrice;
    public int discountPercent;
    public String currency;
    public String description;
    public String material;
    public String frameStyle;
    public String color;
    public String frameSize;
    public int weightGrams;
    public String lensType;
    public String highlightBadge;
    public long viewCount;
    public int stockOnHand;
    public int reservedQuantity;
    public int availableQuantity;
    public String status;
    public boolean deepDiscountToday;
    public List<String> features;
    public List<String> images;

    public static class PagedProducts {
        public List<ProductDto> items;
        public int total;
        public int page;
        public int pageSize;
    }
}
