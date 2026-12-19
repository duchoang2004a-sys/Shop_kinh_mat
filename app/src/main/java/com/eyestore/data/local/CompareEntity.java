package com.eyestore.data.local;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "compare_products")
public class CompareEntity {
    @PrimaryKey
    @NonNull
    public String productId = "";
    public String sku;
    public String name;
    public String brandName;
    public String categoryName;
    public String salePrice;
    public String originalPrice;
    public String material;
    public String frameStyle;
    public String color;
    public String frameSize;
    public int weightGrams;
    public String lensType;
    public int availableQuantity;
    public String status;
    public String primaryImageUrl;
    public long addedAtEpochMs;
}
