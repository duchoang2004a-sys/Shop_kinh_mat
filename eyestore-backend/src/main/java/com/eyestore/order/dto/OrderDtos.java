package com.eyestore.order.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.math.BigDecimal;
import java.util.List;

public final class OrderDtos {
    private OrderDtos() {}

    public record OrderItemInput(
            @NotBlank String productId,
            @Min(value = 1, message = "Số lượng phải >= 1.") int quantity,
            String lensOption,
            BigDecimal expectedUnitPrice
    ) {}

    public record ShippingAddressInput(
            @NotBlank String recipientName,
            @NotBlank String recipientPhone,
            @NotBlank String recipientEmail,
            String country,
            @NotBlank String province,
            String district,
            @NotBlank String ward,
            @NotBlank String streetAddress,
            Double latitude,
            Double longitude,
            String deliveryNote,
            boolean manualFallback,
            String provinceCode,
            String wardCode
    ) {
        public ShippingAddressInput(
                String recipientName, String recipientPhone, String recipientEmail,
                String country, String province, String district, String ward,
                String streetAddress, Double latitude, Double longitude,
                String deliveryNote, boolean manualFallback
        ) {
            this(recipientName, recipientPhone, recipientEmail, country, province, district,
                    ward, streetAddress, latitude, longitude, deliveryNote, manualFallback, null, null);
        }
    }

    public record CreateOrderRequest(
            @NotEmpty(message = "Danh sách sản phẩm không được trống.") @Valid List<OrderItemInput> items,
            @Valid ShippingAddressInput shippingAddress,
            @NotBlank String paymentMethod,
            String idempotencyKey,
            boolean clearCartAfterOrder,
            BigDecimal expectedTotalAmount
    ) {
        public CreateOrderRequest(
                List<OrderItemInput> items,
                ShippingAddressInput shippingAddress,
                String paymentMethod,
                String idempotencyKey,
                boolean clearCartAfterOrder
        ) {
            this(items, shippingAddress, paymentMethod, idempotencyKey, clearCartAfterOrder, null);
        }
    }

    public record RejectOrderRequest(@NotBlank(message = "Bắt buộc nhập lý do từ chối.") String reason) {}
    public record CancelOrderRequest(String reason) {}
}
