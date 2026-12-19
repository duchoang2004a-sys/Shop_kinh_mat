package com.eyestore.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "eyestore")
public class AppProperties {
    private SecurityProps security = new SecurityProps();
    private InventoryProps inventory = new InventoryProps();
    private PaymentProps payment = new PaymentProps();
    private SeedProps seed = new SeedProps();
    private StorageProps storage = new StorageProps();

    public SecurityProps getSecurity() { return security; }
    public void setSecurity(SecurityProps security) { this.security = security; }
    public InventoryProps getInventory() { return inventory; }
    public void setInventory(InventoryProps inventory) { this.inventory = inventory; }
    public PaymentProps getPayment() { return payment; }
    public void setPayment(PaymentProps payment) { this.payment = payment; }
    public SeedProps getSeed() { return seed; }
    public void setSeed(SeedProps seed) { this.seed = seed; }
    public StorageProps getStorage() { return storage; }
    public void setStorage(StorageProps storage) { this.storage = storage; }

    public static class SecurityProps {
        private String jwtSecret;
        private long accessTokenTtlMinutes = 30;
        private long refreshTokenTtlDays = 7;

        public String getJwtSecret() { return jwtSecret; }
        public void setJwtSecret(String jwtSecret) { this.jwtSecret = jwtSecret; }
        public long getAccessTokenTtlMinutes() { return accessTokenTtlMinutes; }
        public void setAccessTokenTtlMinutes(long accessTokenTtlMinutes) { this.accessTokenTtlMinutes = accessTokenTtlMinutes; }
        public long getRefreshTokenTtlDays() { return refreshTokenTtlDays; }
        public void setRefreshTokenTtlDays(long refreshTokenTtlDays) { this.refreshTokenTtlDays = refreshTokenTtlDays; }
    }

    public static class InventoryProps {
        private int reservationTtlMinutes = 30;

        public int getReservationTtlMinutes() { return reservationTtlMinutes; }
        public void setReservationTtlMinutes(int reservationTtlMinutes) { this.reservationTtlMinutes = reservationTtlMinutes; }
    }

    public static class PaymentProps {
        private String webhookHmacSecret;
        private String googlePayEnv = "TEST";
        private boolean visaSandboxEnabled = true;
        private boolean codEnabled = true;

        public String getWebhookHmacSecret() { return webhookHmacSecret; }
        public void setWebhookHmacSecret(String webhookHmacSecret) { this.webhookHmacSecret = webhookHmacSecret; }
        public String getGooglePayEnv() { return googlePayEnv; }
        public void setGooglePayEnv(String googlePayEnv) { this.googlePayEnv = googlePayEnv; }
        public boolean isVisaSandboxEnabled() { return visaSandboxEnabled; }
        public void setVisaSandboxEnabled(boolean visaSandboxEnabled) { this.visaSandboxEnabled = visaSandboxEnabled; }
        public boolean isCodEnabled() { return codEnabled; }
        public void setCodEnabled(boolean codEnabled) { this.codEnabled = codEnabled; }
    }

    public static class SeedProps {
        private boolean enabled = true;
        private String superadminEmail;
        private String superadminPassword;
        private String sellerEmail;
        private String sellerPassword;
        private String customerEmail;
        private String customerPassword;

        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
        public String getSuperadminEmail() { return superadminEmail; }
        public void setSuperadminEmail(String superadminEmail) { this.superadminEmail = superadminEmail; }
        public String getSuperadminPassword() { return superadminPassword; }
        public void setSuperadminPassword(String superadminPassword) { this.superadminPassword = superadminPassword; }
        public String getSellerEmail() { return sellerEmail; }
        public void setSellerEmail(String sellerEmail) { this.sellerEmail = sellerEmail; }
        public String getSellerPassword() { return sellerPassword; }
        public void setSellerPassword(String sellerPassword) { this.sellerPassword = sellerPassword; }
        public String getCustomerEmail() { return customerEmail; }
        public void setCustomerEmail(String customerEmail) { this.customerEmail = customerEmail; }
        public String getCustomerPassword() { return customerPassword; }
        public void setCustomerPassword(String customerPassword) { this.customerPassword = customerPassword; }
    }

    public static class StorageProps {
        private String uploadDir = "uploads";
        private long maxImageBytes = 5L * 1024L * 1024L;

        public String getUploadDir() { return uploadDir; }
        public void setUploadDir(String uploadDir) { this.uploadDir = uploadDir; }
        public long getMaxImageBytes() { return maxImageBytes; }
        public void setMaxImageBytes(long maxImageBytes) { this.maxImageBytes = maxImageBytes; }
    }
}
