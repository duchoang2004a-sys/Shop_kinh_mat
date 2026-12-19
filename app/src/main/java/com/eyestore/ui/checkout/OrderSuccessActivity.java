package com.eyestore.ui.checkout;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import androidx.appcompat.app.AppCompatActivity;
import com.eyestore.core.constants.IntentKeys;
import com.eyestore.core.utils.CurrencyUtils;
import com.eyestore.data.model.OrderDto;
import com.eyestore.data.repository.OrderRepository;
import com.eyestore.data.repository.RepoCallback;
import com.eyestore.databinding.ActivityOrderSuccessBinding;
import com.eyestore.domain.rules.OrderFlowRules;
import com.eyestore.navigation.RoleNavigator;
import com.eyestore.ui.orders.OrderTrackingActivity;

import java.math.BigDecimal;

public class OrderSuccessActivity extends AppCompatActivity {
    private ActivityOrderSuccessBinding binding;
    private final OrderRepository orderRepository = new OrderRepository();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityOrderSuccessBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        String orderId = getIntent() != null ? getIntent().getStringExtra(IntentKeys.EXTRA_ORDER_ID) : "";
        String orderCode = getIntent() != null ? getIntent().getStringExtra("extra_order_code") : "";
        String totalRaw = getIntent() != null ? getIntent().getStringExtra("extra_order_total") : "0";
        String method = getIntent() != null ? getIntent().getStringExtra("extra_order_method") : "COD";

        BigDecimal initialTotal = BigDecimal.ZERO;
        try {
            if (totalRaw != null && !totalRaw.isBlank()) initialTotal = new BigDecimal(totalRaw);
        } catch (NumberFormatException ignored) {}

        binding.txtSuccessOrderSummary.setText(
                "Mã đơn hàng: " + ((orderCode != null && !orderCode.isBlank()) ? orderCode : orderId)
                        + "\nPhương thức dự kiến: " + OrderFlowRules.formatProviderLabel(method)
                        + "\nTổng tiền: " + CurrencyUtils.formatVnd(initialTotal)
        );

        if (orderId != null && !orderId.isBlank()) {
            loadOrderDetail(orderId);
        }

        binding.btnTrackOrder.setOnClickListener(v -> {
            Intent track = new Intent(this, OrderTrackingActivity.class);
            track.putExtra(IntentKeys.EXTRA_ORDER_ID, orderId);
            startActivity(track);
            finish();
        });

        binding.btnBackHome.setOnClickListener(v -> {
            RoleNavigator.navigateHome(this);
            finish();
        });
    }

    private void loadOrderDetail(String orderId) {
        binding.progressOrderSuccess.setVisibility(View.VISIBLE);
        orderRepository.getOrderDetail(orderId, new RepoCallback<>() {
            @Override
            public void onSuccess(OrderDto o) {
                runOnUiThread(() -> {
                    binding.progressOrderSuccess.setVisibility(View.GONE);
                    if (o == null) return;
                    binding.txtSuccessBadge.setText(
                            OrderFlowRules.formatOrderStatusLabel(o.orderStatus) + " (" + o.orderStatus + ")"
                    );
                    if ("PAID".equals(o.orderStatus) || "PAID".equals(o.paymentStatus)) {
                        binding.txtSuccessTitle.setText("Thanh toán & xác nhận hoàn tất");
                        binding.txtSuccessNotice.setText("Đơn hàng của bạn đã được thanh toán thành công và chuyển sang khâu chuẩn bị giao hàng.");
                    } else if ("APPROVED_AWAITING_PAYMENT".equals(o.orderStatus)) {
                        binding.txtSuccessNotice.setText("Đơn hàng đã được duyệt. Nhấn \"Xem đơn hàng của tôi\" để tiến hành thanh toán.");
                    }

                    StringBuilder summary = new StringBuilder();
                    summary.append("Mã đơn hàng: #").append(o.orderCode != null ? o.orderCode : o.id)
                            .append("\nThời gian tạo: ").append(o.createdAt != null ? o.createdAt : "-")
                            .append("\nTrạng thái đơn: ").append(OrderFlowRules.formatOrderStatusLabel(o.orderStatus))
                            .append("\nThanh toán: ").append(OrderFlowRules.formatPaymentStatusLabel(o.paymentStatus))
                            .append(" (").append(OrderFlowRules.formatProviderLabel(o.intendedPaymentMethod)).append(")")
                            .append("\nTạm tính: ").append(CurrencyUtils.formatVnd(o.subtotalAmount))
                            .append("\nPhí vận chuyển: ").append(CurrencyUtils.formatVnd(o.shippingFee))
                            .append("\nTổng cộng: ").append(CurrencyUtils.formatVnd(o.totalAmount));
                    if (o.shippingAddress != null) {
                        summary.append("\n\nNgười nhận: ").append(o.shippingAddress.recipientName)
                                .append(" — ").append(o.shippingAddress.recipientPhone)
                                .append("\nĐịa chỉ: ").append(o.shippingAddress.streetAddress)
                                .append(", ").append(o.shippingAddress.ward)
                                .append(", ").append(o.shippingAddress.district)
                                .append(", ").append(o.shippingAddress.province);
                    }
                    binding.txtSuccessOrderSummary.setText(summary.toString());

                    if (o.items != null && !o.items.isEmpty()) {
                        StringBuilder itemsSb = new StringBuilder("Sản phẩm trong đơn:\n");
                        for (OrderDto.OrderItemDto item : o.items) {
                            itemsSb.append("• ").append(item.productNameSnapshot)
                                    .append(" (").append(item.lensOption).append(")")
                                    .append(" ×").append(item.quantity)
                                    .append(" — ").append(CurrencyUtils.formatVnd(item.lineTotal))
                                    .append("\n");
                        }
                        binding.txtSuccessItemsDetail.setText(itemsSb.toString().trim());
                        binding.txtSuccessItemsDetail.setVisibility(View.VISIBLE);
                    }
                });
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {
                runOnUiThread(() -> binding.progressOrderSuccess.setVisibility(View.GONE));
            }
        });
    }
}
