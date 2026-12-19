package com.eyestore.data.model;

import java.math.BigDecimal;

public class ShippingQuoteDto {
    public BigDecimal shippingFee;
    public BigDecimal originalShippingFee;
    public BigDecimal shippingDiscount;
    public BigDecimal distanceKm;
    public boolean distanceEstimated;
    public String calculationMode;
    public String warehouseName;
    public Double warehouseLat;
    public Double warehouseLng;
    public String note;
}
