package com.eyestore.data.model;

import com.google.gson.annotations.SerializedName;

import java.math.BigDecimal;

public class AddressDto {
    public String id;
    public String userId;
    public String recipientName;
    public String recipientPhone;
    public String recipientEmail;
    public String country;
    public String provinceCode;
    public String province;
    public String district;
    public String wardCode;
    public String ward;
    public String streetAddress;
    public BigDecimal latitude;
    public BigDecimal longitude;
    public String deliveryNote;

    @SerializedName(value = "default", alternate = {"isDefault"})
    public boolean isDefault;

    public String createdAt;
    public String updatedAt;

    public String formatFullAddress() {
        StringBuilder sb = new StringBuilder();
        if (streetAddress != null && !streetAddress.isBlank()) sb.append(streetAddress.trim());
        if (ward != null && !ward.isBlank()) sb.append(", ").append(ward.trim());
        if (district != null && !district.isBlank()) sb.append(", ").append(district.trim());
        if (province != null && !province.isBlank()) sb.append(", ").append(province.trim());
        return sb.toString();
    }

    public static class VnProvinceDto {
        public String code;
        public String name;
        public String normalizedName;
        public String regionZone;
        public BigDecimal centerLat;
        public BigDecimal centerLng;
        public BigDecimal surcharge;
        @SerializedName(value = "active", alternate = {"isActive"})
        public boolean isActive;
        public String datasetVersion;
        public String datasetSource;
    }

    public static class VnWardDto {
        public String code;
        public String provinceCode;
        public String name;
        public String normalizedName;
        public String unitType;
        public BigDecimal centerLat;
        public BigDecimal centerLng;
        @SerializedName(value = "active", alternate = {"isActive"})
        public boolean isActive;
        public String datasetVersion;
    }

    public static class VnDivisionSearchDto {
        public String type;
        public String code;
        public String name;
        public String provinceCode;
        public String provinceName;
        public Double centerLat;
        public Double centerLng;
        public String unitType;
    }
}
