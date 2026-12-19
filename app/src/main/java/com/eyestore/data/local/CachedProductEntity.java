package com.eyestore.data.local;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "cached_products")
public class CachedProductEntity {
    @PrimaryKey
    @NonNull
    public String id = "";
    public String sku;
    public String name;
    public String brandName;
    public String categoryName;
    public String salePrice;
    public String originalPrice;
    public String material;
    public String frameStyle;
    public String color;
    public int availableQuantity;
    public String primaryImageUrl;
    public long cachedAtEpochMs;
}
