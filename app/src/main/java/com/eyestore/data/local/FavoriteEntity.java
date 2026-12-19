package com.eyestore.data.local;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "favorite_products")
public class FavoriteEntity {
    @PrimaryKey
    @NonNull
    public String productId = "";
    public String userId;
    public String sku;
    public String name;
    public String brandName;
    public String categoryName;
    public String salePrice;
    public String originalPrice;
    public int discountPercent;
    public String material;
    public String frameStyle;
    public String color;
    public String frameSize;
    public int weightGrams;
    public String lensType;
    public int availableQuantity;
    public String status;
    public String primaryImageUrl;
    public String syncState; // SYNCED, PENDING_ADD, PENDING_REMOVE
    public long updatedAtEpochMs;
}
