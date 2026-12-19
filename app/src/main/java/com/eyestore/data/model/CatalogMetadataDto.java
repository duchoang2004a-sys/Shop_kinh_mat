package com.eyestore.data.model;

import java.util.List;

public class CatalogMetadataDto {
    public List<CategoryItem> categories;
    public List<BrandItem> brands;

    public static class CategoryItem {
        public String id;
        public String name;
        public String slug;
        public String description;
    }

    public static class BrandItem {
        public String id;
        public String name;
        public String slug;
        public String originCountry;
        public String country;
    }
}
