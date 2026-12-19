package com.eyestore.shipping;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "shipments")
public class Shipment {
    @Id
    @Column(length = 64)
    private String id;

    @Column(name = "order_id", nullable = false, unique = true, length = 64)
    private String orderId;

    @Column(name = "distance_km", precision = 8, scale = 2)
    private BigDecimal distanceKm;

    @Column(name = "calculation_mode", nullable = false, length = 40)
    private String calculationMode;

    @Column(name = "original_shipping_fee", nullable = false, precision = 19, scale = 2)
    private BigDecimal originalShippingFee = BigDecimal.ZERO;

    @Column(name = "shipping_discount", nullable = false, precision = 19, scale = 2)
    private BigDecimal shippingDiscount = BigDecimal.ZERO;

    @Column(name = "shipping_fee", nullable = false, precision = 19, scale = 2)
    private BigDecimal shippingFee;

    @Column(name = "warehouse_lat", precision = 10, scale = 7)
    private BigDecimal warehouseLat;

    @Column(name = "warehouse_lng", precision = 10, scale = 7)
    private BigDecimal warehouseLng;

    @Column(name = "tracking_code", length = 80)
    private String trackingCode;

    @Column(name = "shipment_status", nullable = false, length = 40)
    private String shipmentStatus;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getOrderId() { return orderId; }
    public void setOrderId(String orderId) { this.orderId = orderId; }
    public BigDecimal getDistanceKm() { return distanceKm; }
    public void setDistanceKm(BigDecimal distanceKm) { this.distanceKm = distanceKm; }
    public String getCalculationMode() { return calculationMode; }
    public void setCalculationMode(String calculationMode) { this.calculationMode = calculationMode; }
    public BigDecimal getOriginalShippingFee() { return originalShippingFee; }
    public void setOriginalShippingFee(BigDecimal originalShippingFee) { this.originalShippingFee = originalShippingFee; }
    public BigDecimal getShippingDiscount() { return shippingDiscount; }
    public void setShippingDiscount(BigDecimal shippingDiscount) { this.shippingDiscount = shippingDiscount; }
    public BigDecimal getShippingFee() { return shippingFee; }
    public void setShippingFee(BigDecimal shippingFee) { this.shippingFee = shippingFee; }
    public BigDecimal getWarehouseLat() { return warehouseLat; }
    public void setWarehouseLat(BigDecimal warehouseLat) { this.warehouseLat = warehouseLat; }
    public BigDecimal getWarehouseLng() { return warehouseLng; }
    public void setWarehouseLng(BigDecimal warehouseLng) { this.warehouseLng = warehouseLng; }
    public String getTrackingCode() { return trackingCode; }
    public void setTrackingCode(String trackingCode) { this.trackingCode = trackingCode; }
    public String getShipmentStatus() { return shipmentStatus; }
    public void setShipmentStatus(String shipmentStatus) { this.shipmentStatus = shipmentStatus; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
