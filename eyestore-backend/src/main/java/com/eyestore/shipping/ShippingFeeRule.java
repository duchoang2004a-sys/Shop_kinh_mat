package com.eyestore.shipping;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "shipping_fee_rules")
public class ShippingFeeRule {
    @Id
    @Column(length = 64)
    private String id;

    @Column(name = "rule_name", nullable = false, length = 120)
    private String ruleName;

    @Column(name = "warehouse_name", nullable = false, length = 150)
    private String warehouseName = "Kho Trung Tâm EyeStore TP.HCM";

    @Column(name = "warehouse_lat", nullable = false, precision = 10, scale = 7)
    private BigDecimal warehouseLat = BigDecimal.valueOf(10.7745);

    @Column(name = "warehouse_lng", nullable = false, precision = 10, scale = 7)
    private BigDecimal warehouseLng = BigDecimal.valueOf(106.7036);

    @Column(name = "base_fee", nullable = false, precision = 19, scale = 2)
    private BigDecimal baseFee;

    @Column(name = "tier1_max_km", nullable = false, precision = 8, scale = 2)
    private BigDecimal tier1MaxKm;

    @Column(name = "tier2_max_km", nullable = false, precision = 8, scale = 2)
    private BigDecimal tier2MaxKm;

    @Column(name = "tier2_per_km_fee", nullable = false, precision = 19, scale = 2)
    private BigDecimal tier2PerKmFee;

    @Column(name = "remote_surcharge", nullable = false, precision = 19, scale = 2)
    private BigDecimal remoteSurcharge;

    @Column(name = "fallback_fee", nullable = false, precision = 19, scale = 2)
    private BigDecimal fallbackFee;

    @Column(name = "free_shipping_threshold", nullable = false, precision = 19, scale = 2)
    private BigDecimal freeShippingThreshold;

    @Column(name = "shipping_discount_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal shippingDiscountAmount = BigDecimal.ZERO;

    @Column(name = "shipping_discount_min_subtotal", nullable = false, precision = 19, scale = 2)
    private BigDecimal shippingDiscountMinSubtotal = BigDecimal.valueOf(500_000);

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getRuleName() { return ruleName; }
    public void setRuleName(String ruleName) { this.ruleName = ruleName; }
    public String getWarehouseName() { return warehouseName; }
    public void setWarehouseName(String warehouseName) { this.warehouseName = warehouseName; }
    public BigDecimal getWarehouseLat() { return warehouseLat; }
    public void setWarehouseLat(BigDecimal warehouseLat) { this.warehouseLat = warehouseLat; }
    public BigDecimal getWarehouseLng() { return warehouseLng; }
    public void setWarehouseLng(BigDecimal warehouseLng) { this.warehouseLng = warehouseLng; }
    public BigDecimal getBaseFee() { return baseFee; }
    public void setBaseFee(BigDecimal baseFee) { this.baseFee = baseFee; }
    public BigDecimal getTier1MaxKm() { return tier1MaxKm; }
    public void setTier1MaxKm(BigDecimal tier1MaxKm) { this.tier1MaxKm = tier1MaxKm; }
    public BigDecimal getTier2MaxKm() { return tier2MaxKm; }
    public void setTier2MaxKm(BigDecimal tier2MaxKm) { this.tier2MaxKm = tier2MaxKm; }
    public BigDecimal getTier2PerKmFee() { return tier2PerKmFee; }
    public void setTier2PerKmFee(BigDecimal tier2PerKmFee) { this.tier2PerKmFee = tier2PerKmFee; }
    public BigDecimal getRemoteSurcharge() { return remoteSurcharge; }
    public void setRemoteSurcharge(BigDecimal remoteSurcharge) { this.remoteSurcharge = remoteSurcharge; }
    public BigDecimal getFallbackFee() { return fallbackFee; }
    public void setFallbackFee(BigDecimal fallbackFee) { this.fallbackFee = fallbackFee; }
    public BigDecimal getFreeShippingThreshold() { return freeShippingThreshold; }
    public void setFreeShippingThreshold(BigDecimal freeShippingThreshold) { this.freeShippingThreshold = freeShippingThreshold; }
    public BigDecimal getShippingDiscountAmount() { return shippingDiscountAmount; }
    public void setShippingDiscountAmount(BigDecimal shippingDiscountAmount) { this.shippingDiscountAmount = shippingDiscountAmount; }
    public BigDecimal getShippingDiscountMinSubtotal() { return shippingDiscountMinSubtotal; }
    public void setShippingDiscountMinSubtotal(BigDecimal shippingDiscountMinSubtotal) { this.shippingDiscountMinSubtotal = shippingDiscountMinSubtotal; }
    public boolean isActive() { return isActive; }
    public void setActive(boolean active) { isActive = active; }
}
