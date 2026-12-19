package com.eyestore.ui.checkout;

public interface MapProvider {
    String getProviderName();
    String getWarehouseName();
    double[] getDefaultWarehouseCoordinates();
    boolean isAvailable();
    boolean isWithinServiceArea(double latitude, double longitude);
}
