package com.eyestore.domain.rules;

import com.eyestore.data.model.OrderDto;

import java.util.ArrayList;
import java.util.List;

public final class OrderFlowRules {
    private OrderFlowRules() {}

    public static boolean canCustomerPay(String orderStatus) {
        return "APPROVED_AWAITING_PAYMENT".equals(orderStatus);
    }

    public static boolean canCustomerCancel(String orderStatus) {
        return "PENDING_APPROVAL".equals(orderStatus)
                || "APPROVED_AWAITING_PAYMENT".equals(orderStatus)
                || "PAYMENT_PROCESSING".equals(orderStatus);
    }

    public static boolean canSellerApproveOrReject(String orderStatus) {
        return "PENDING_APPROVAL".equals(orderStatus);
    }

    public static String nextFulfillmentStatus(String orderStatus) {
        if ("PAID".equals(orderStatus)) return "PROCESSING";
        if ("PROCESSING".equals(orderStatus)) return "SHIPPING";
        if ("SHIPPING".equals(orderStatus)) return "DELIVERED";
        return null;
    }

    public static String normalizePaymentProvider(String rawProvider) {
        if (rawProvider == null) return "COD";
        String upper = rawProvider.trim().toUpperCase();
        if ("GOOGLE_PAY".equals(upper)) return "GOOGLE_PAY_TEST";
        if ("VISA".equals(upper)) return "VISA_SANDBOX";
        if ("VIETQR".equals(upper) || "BANK_QR".equals(upper)) return "BANK_TRANSFER_QR";
        return upper;
    }

    public static boolean isPaymentConfirmed(String paymentStatus) {
        return "PAID".equals(paymentStatus) || "AUTHORIZED".equals(paymentStatus);
    }

    public static String formatOrderStatusLabel(String status) {
        if (status == null) return "Không rõ";
        return switch (status) {
            case "PENDING_APPROVAL" -> "Chờ duyệt";
            case "APPROVED_AWAITING_PAYMENT" -> "Đã duyệt - Chờ thanh toán";
            case "PAYMENT_PROCESSING" -> "Đang xử lý thanh toán";
            case "PAID" -> "Đã thanh toán";
            case "PROCESSING" -> "Đang xử lý";
            case "SHIPPING" -> "Đang giao";
            case "DELIVERED" -> "Đã giao";
            case "REJECTED" -> "Đã từ chối";
            case "CANCELLED" -> "Đã hủy";
            case "EXPIRED" -> "Hết hạn giữ hàng";
            default -> status;
        };
    }

    public static String formatPaymentStatusLabel(String status) {
        if (status == null) return "Chưa thanh toán";
        return switch (status) {
            case "UNPAID" -> "Chưa thanh toán";
            case "PENDING" -> "Đang chờ xác nhận (PENDING)";
            case "AUTHORIZED" -> "COD đã xác nhận";
            case "PAID" -> "Đã thanh toán";
            case "FAILED" -> "Thanh toán thất bại";
            case "REFUNDED" -> "Đã hoàn tiền";
            default -> status;
        };
    }

    public static String formatProviderLabel(String provider) {
        if (provider == null) return "COD";
        return switch (provider) {
            case "VISA_SANDBOX" -> "Thẻ Visa / Mastercard (Sandbox)";
            case "GOOGLE_PAY_TEST", "GOOGLE_PAY" -> "Google Pay (Sandbox Test)";
            case "BANK_TRANSFER_QR" -> "Chuyển khoản QR Ngân hàng (VietQR)";
            case "COD" -> "Thanh toán khi nhận hàng (COD)";
            default -> provider;
        };
    }

    public static List<OrderDto> filterOrders(List<OrderDto> source, String filterKey) {
        List<OrderDto> out = new ArrayList<>();
        if (source == null) return out;
        if (filterKey == null || filterKey.isBlank() || "ALL".equals(filterKey)) {
            out.addAll(source);
            return out;
        }
        for (OrderDto o : source) {
            if (o == null || o.orderStatus == null) continue;
            if ("IN_PROGRESS".equals(filterKey)) {
                if ("APPROVED_AWAITING_PAYMENT".equals(o.orderStatus)
                        || "PAYMENT_PROCESSING".equals(o.orderStatus)
                        || "PAID".equals(o.orderStatus)
                        || "PROCESSING".equals(o.orderStatus)
                        || "SHIPPING".equals(o.orderStatus)) {
                    out.add(o);
                }
            } else if ("APPROVED_ALL".equals(filterKey)) {
                if (!"PENDING_APPROVAL".equals(o.orderStatus)
                        && !"REJECTED".equals(o.orderStatus)
                        && !"CANCELLED".equals(o.orderStatus)
                        && !"EXPIRED".equals(o.orderStatus)) {
                    out.add(o);
                }
            } else if ("PAID_ONLY".equals(filterKey)) {
                if ("PAID".equals(o.paymentStatus) || "PAID".equals(o.orderStatus)) {
                    out.add(o);
                }
            } else if ("CLOSED".equals(filterKey)) {
                if ("REJECTED".equals(o.orderStatus)
                        || "CANCELLED".equals(o.orderStatus)
                        || "EXPIRED".equals(o.orderStatus)) {
                    out.add(o);
                }
            } else if (filterKey.equals(o.orderStatus)) {
                out.add(o);
            }
        }
        return out;
    }
}
