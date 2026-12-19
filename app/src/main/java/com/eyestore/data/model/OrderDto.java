package com.eyestore.data.model;

import java.math.BigDecimal;
import java.util.List;

public class OrderDto {
    public String id;
    public String orderCode;
    public String userId;
    public String orderStatus;
    public String paymentStatus;
    public String intendedPaymentMethod;
    public BigDecimal subtotalAmount;
    public BigDecimal shippingFee;
    public BigDecimal shippingDiscount;
    public BigDecimal totalAmount;
    public String currency;
    public String rejectionReason;
    public String approvedBy;
    public String approvedByName;
    public String approvedAt;
    public String reservationExpiresAt;
    public String createdAt;
    public String updatedAt;

    public List<OrderItemDto> items;
    public ShippingAddressDto shippingAddress;
    public ShipmentDto shipment;
    public List<PaymentDto> payments;

    public static class OrderItemDto {
        public String id;
        public String orderId;
        public String productId;
        public String skuSnapshot;
        public String productNameSnapshot;
        public String imageSnapshot;
        public String lensOption;
        public BigDecimal unitPriceSnapshot;
        public int quantity;
        public BigDecimal lineTotal;
    }

    public static class ShippingAddressDto {
        public String id;
        public String orderId;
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
        public boolean manualFallback;
    }

    public static class ShipmentDto {
        public String id;
        public String orderId;
        public BigDecimal distanceKm;
        public String calculationMode;
        public BigDecimal originalShippingFee;
        public BigDecimal shippingDiscount;
        public BigDecimal shippingFee;
        public boolean distanceEstimated;
        public BigDecimal warehouseLat;
        public BigDecimal warehouseLng;
        public String trackingCode;
        public String shipmentStatus;
        public String updatedAt;
    }
}
