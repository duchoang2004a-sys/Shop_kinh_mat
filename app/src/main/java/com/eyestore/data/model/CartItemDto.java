package com.eyestore.data.model;

import java.math.BigDecimal;
import java.util.List;

public class CartItemDto {
    public String id;
    public String productId;
    public String name;
    public String imageUrl;
    public String lensOption;
    public BigDecimal unitPrice;
    public BigDecimal unitPriceSnapshot;
    public boolean priceChanged;
    public int quantity;
    public BigDecimal lineTotal;
    public int availableQuantity;
    public boolean active;
    public boolean selected = true;

    public static class CartPayload {
        public String id;
        public List<CartItemDto> items;
        public BigDecimal subtotal;
    }
}
