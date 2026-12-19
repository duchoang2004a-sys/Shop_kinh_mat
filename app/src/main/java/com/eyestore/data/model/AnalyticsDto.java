package com.eyestore.data.model;

import java.math.BigDecimal;
import java.util.List;

public class AnalyticsDto {
    public int periodDays;
    public int totalProducts;
    public long activeProducts;
    public long outOfStock;
    public long lowStock;
    public long pendingOrders;
    public long awaitingPaymentOrders;
    public long processingOrders;
    public long shippingOrders;
    public long deliveredOrders;
    public int totalOrders;
    public BigDecimal revenue;
    public BigDecimal periodRevenue;
    public long totalUsers;
    public long lockedUsers;
    public long customerCount;
    public long sellerCount;
    public long adminCount;
    public long anomalyPaymentsCount;

    public List<RevenuePoint> revenueSeries;
    public List<StatusSlice> ordersByStatus;
    public List<TopProductStat> topProducts;
    public List<LowStockItem> lowStockProducts;

    public static class RevenuePoint {
        public String date;
        public String label;
        public BigDecimal revenue;
        public long orderCount;
    }

    public static class StatusSlice {
        public String key;
        public String label;
        public long count;
    }

    public static class TopProductStat {
        public String id;
        public String sku;
        public String name;
        public BigDecimal salePrice;
        public int soldQuantity;
        public BigDecimal revenue;
        public long viewCount;
        public int availableQuantity;
        public String imageUrl;
    }

    public static class LowStockItem {
        public String id;
        public String sku;
        public String name;
        public int availableQuantity;
        public int stockOnHand;
        public String imageUrl;
    }
}
