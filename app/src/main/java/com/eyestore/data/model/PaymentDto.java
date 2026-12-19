package com.eyestore.data.model;

import java.math.BigDecimal;

public class PaymentDto {
    public String id;
    public String orderId;
    public String orderCode;
    public String provider;
    public String providerMode;
    public String status;
    public BigDecimal amount;
    public String currency;
    public String providerTransactionId;
    public String failureReason;
    public String qrPayload;
    public String qrReference;
    public String qrExpiresAt;
    public String bankBin;
    public String bankName;
    public String bankAccountNumber;
    public String bankAccountName;
    public String bankTransactionRef;
    public String confirmedBy;
    public String confirmedByName;
    public String confirmedAt;
    public String confirmationNote;
    public boolean reviewRequired;
    public String anomalyReason;
    public String refundStatus;
    public String createdAt;
    public String updatedAt;

    public static class PaymentConfigDto {
        public boolean googlePayAvailable;
        public String googlePayMode;
        public boolean visaAvailable;
        public String visaMode;
        public boolean bankQrAvailable;
        public String bankQrMode;
        public boolean codAvailable;
        public String codMode;
        public String bankName;
        public String bankBin;
        public Integer qrTtlMinutes;
    }
}
