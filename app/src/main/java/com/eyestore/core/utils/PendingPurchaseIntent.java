package com.eyestore.core.utils;

public class PendingPurchaseIntent {
    private final String productId;
    private final int quantity;
    private final String action;
    private final String lensOption;

    public PendingPurchaseIntent(String productId, int quantity, String action, String lensOption) {
        this.productId = productId;
        this.quantity = quantity;
        this.action = action;
        this.lensOption = lensOption;
    }

    public String getProductId() { return productId; }
    public int getQuantity() { return quantity; }
    public String getAction() { return action; }
    public String getLensOption() { return lensOption; }
}
