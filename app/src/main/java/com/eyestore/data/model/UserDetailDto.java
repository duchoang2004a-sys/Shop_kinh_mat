package com.eyestore.data.model;

import java.math.BigDecimal;
import java.util.List;

public class UserDetailDto {
    public String id;
    public String fullName;
    public String email;
    public String phone;
    public String status;
    public boolean emailVerified;
    public String createdAt;
    public String updatedAt;
    public List<String> roles;
    public int orderCount;
    public List<UserOrderBrief> recentOrders;
    public List<AuditLogDto> recentAuditLogs;

    public static class UserOrderBrief {
        public String id;
        public String orderCode;
        public String orderStatus;
        public String paymentStatus;
        public BigDecimal totalAmount;
        public String createdAt;
    }
}
