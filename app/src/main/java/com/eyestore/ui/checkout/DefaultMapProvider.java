package com.eyestore.ui.checkout;

import com.eyestore.domain.rules.VietnamAddressCatalog;

public class DefaultMapProvider implements MapProvider {
    @Override
    public String getProviderName() {
        return "EyeStore Interactive Vietnam Vector Map (No-Billing Local Engine)";
    }

    @Override
    public String getWarehouseName() {
        return "Kho Trung Tâm EyeStore TP.HCM";
    }

    @Override
    public double[] getDefaultWarehouseCoordinates() {
        return new double[]{10.7745, 106.7036};
    }

    @Override
    public boolean isAvailable() {
        return true;
    }

    @Override
    public boolean isWithinServiceArea(double latitude, double longitude) {
        return VietnamAddressCatalog.isWithinVietnamServiceArea(latitude, longitude);
    }
}
