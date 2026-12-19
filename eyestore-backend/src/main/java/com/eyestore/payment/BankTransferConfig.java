package com.eyestore.payment;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "bank_transfer_configs")
public class BankTransferConfig {
    @Id
    @Column(length = 64)
    private String id;

    @Column(name = "bank_bin", nullable = false, length = 20)
    private String bankBin;

    @Column(name = "bank_name", nullable = false, length = 120)
    private String bankName;

    @Column(name = "account_number", nullable = false, length = 64)
    private String accountNumber;

    @Column(name = "account_name", nullable = false, length = 150)
    private String accountName;

    @Column(name = "qr_ttl_minutes", nullable = false)
    private int qrTtlMinutes = 15;

    @Column(name = "provider_mode", nullable = false, length = 40)
    private String providerMode = "MANUAL_VERIFICATION";

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @Column(name = "updated_by", length = 64)
    private String updatedBy;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getBankBin() { return bankBin; }
    public void setBankBin(String bankBin) { this.bankBin = bankBin; }
    public String getBankName() { return bankName; }
    public void setBankName(String bankName) { this.bankName = bankName; }
    public String getAccountNumber() { return accountNumber; }
    public void setAccountNumber(String accountNumber) { this.accountNumber = accountNumber; }
    public String getAccountName() { return accountName; }
    public void setAccountName(String accountName) { this.accountName = accountName; }
    public int getQrTtlMinutes() { return qrTtlMinutes; }
    public void setQrTtlMinutes(int qrTtlMinutes) { this.qrTtlMinutes = qrTtlMinutes; }
    public String getProviderMode() { return providerMode; }
    public void setProviderMode(String providerMode) { this.providerMode = providerMode; }
    public boolean isActive() { return isActive; }
    public void setActive(boolean active) { isActive = active; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
