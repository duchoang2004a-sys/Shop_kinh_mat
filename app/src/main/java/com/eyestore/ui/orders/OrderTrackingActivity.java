package com.eyestore.ui.orders;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;
import com.eyestore.R;
import com.eyestore.core.constants.IntentKeys;
import com.eyestore.core.utils.CurrencyUtils;
import com.eyestore.data.model.OrderDto;
import com.eyestore.data.model.OrderHistoryDto;
import com.eyestore.data.model.PaymentDto;
import com.eyestore.databinding.ActivityOrderTrackingBinding;
import com.eyestore.databinding.ItemTrackingStepBinding;
import com.eyestore.domain.rules.OrderFlowRules;
import com.eyestore.navigation.RoleNavigator;
import com.eyestore.ui.checkout.PaymentSelectionActivity;
import com.eyestore.ui.checkout.QrPaymentActivity;
import com.eyestore.ui.common.UiState;
import com.eyestore.ui.profile.PaymentHistoryActivity;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class OrderTrackingActivity extends AppCompatActivity {
    private static final String[] MILESTONE_KEYS = {
            "PENDING_APPROVAL", "APPROVED_AWAITING_PAYMENT", "PAID", "PROCESSING", "SHIPPING", "DELIVERED"
    };
    private static final String[] MILESTONE_LABELS = {
            "Đặt hàng & Chờ duyệt",
            "Đã duyệt • Chờ thanh toán",
            "Đã thanh toán",
            "Đang chuẩn bị kính",
            "Đang giao hàng",
            "Giao thành công"
    };

    private ActivityOrderTrackingBinding binding;
    private OrdersViewModel viewModel;
    private String orderId;
    private OrderDto currentOrder;
    private List<OrderHistoryDto> currentHistory = List.of();
    private PaymentDto pendingQrPayment;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityOrderTrackingBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        orderId = getIntent() != null ? getIntent().getStringExtra(IntentKeys.EXTRA_ORDER_ID) : null;
        if (orderId == null || orderId.isBlank()) {
            Toast.makeText(this, "Không tìm thấy mã đơn hàng.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        viewModel = new ViewModelProvider(this).get(OrdersViewModel.class);
        binding.btnBack.setOnClickListener(v -> finish());
        binding.btnViewPaymentHistory.setOnClickListener(v ->
                startActivity(new Intent(this, PaymentHistoryActivity.class)));
        binding.btnGoHome.setOnClickListener(v -> {
            RoleNavigator.navigateHome(this);
            finish();
        });

        binding.btnPayNow.setOnClickListener(v -> {
            if (currentOrder == null || !OrderFlowRules.canCustomerPay(currentOrder.orderStatus)) {
                Toast.makeText(this, "Đơn hàng chưa ở trạng thái cho phép thanh toán.", Toast.LENGTH_SHORT).show();
                return;
            }
            Intent payIntent = new Intent(this, PaymentSelectionActivity.class);
            payIntent.putExtra(IntentKeys.EXTRA_ORDER_ID, currentOrder.id);
            payIntent.putExtra("provider", OrderFlowRules.normalizePaymentProvider(currentOrder.intendedPaymentMethod));
            payIntent.putExtra("amount", currentOrder.totalAmount != null ? currentOrder.totalAmount.toPlainString() : "0");
            startActivity(payIntent);
        });

        binding.btnOpenQr.setOnClickListener(v -> {
            if (pendingQrPayment != null) {
                Intent qr = new Intent(this, QrPaymentActivity.class);
                qr.putExtra(IntentKeys.EXTRA_PAYMENT_ID, pendingQrPayment.id);
                qr.putExtra(IntentKeys.EXTRA_ORDER_ID, currentOrder.id);
                startActivity(qr);
            }
        });

        binding.btnCancelOrder.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("Xác nhận hủy đơn hàng")
                .setMessage("Bạn có chắc chắn muốn hủy đơn #"
                        + (currentOrder != null && currentOrder.orderCode != null ? currentOrder.orderCode : orderId)
                        + "? Tồn kho giữ chỗ sẽ được hoàn lại.")
                .setPositiveButton("Xác nhận hủy", (d, w) -> {
                    binding.btnCancelOrder.setEnabled(false);
                    viewModel.cancelOrder(orderId);
                })
                .setNegativeButton("Không", null)
                .show());

        viewModel.getDetailState().observe(this, state -> {
            if (state == null) return;
            binding.progressTracking.setVisibility(state.status == UiState.Status.LOADING ? View.VISIBLE : View.GONE);

            if (state.status == UiState.Status.SUCCESS && state.data != null) {
                binding.txtTrackingError.setVisibility(View.GONE);
                renderOrder(state.data);
                renderVisualTimeline();
            } else if (state.status == UiState.Status.ERROR || state.status == UiState.Status.OFFLINE) {
                binding.btnCancelOrder.setEnabled(true);
                if (state.message != null) {
                    binding.txtTrackingError.setText(state.message);
                    binding.txtTrackingError.setVisibility(View.VISIBLE);
                }
            }
        });

        viewModel.getHistoryState().observe(this, history -> {
            currentHistory = history != null ? history : List.of();
            renderVisualTimeline();
            if (currentHistory.isEmpty()) return;
            StringBuilder sb = new StringBuilder("Nhật ký trạng thái:\n");
            for (OrderHistoryDto h : currentHistory) {
                sb.append("• ").append(OrderFlowRules.formatOrderStatusLabel(h.toStatus));
                if (h.note != null && !h.note.isBlank()) {
                    sb.append(" — ").append(h.note);
                }
                if (h.createdAt != null) {
                    sb.append("\n  ").append(h.createdAt);
                }
                sb.append("\n");
            }
            binding.txtTrackingTimeline.setText(sb.toString().trim());
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (viewModel != null && orderId != null) {
            viewModel.loadTracking(orderId);
        }
    }

    private void renderVisualTimeline() {
        if (currentOrder == null || binding == null) return;
        binding.containerVisualTimeline.removeAllViews();

        Map<String, OrderHistoryDto> historyByStatus = new HashMap<>();
        for (OrderHistoryDto h : currentHistory) {
            if (h.toStatus != null) {
                historyByStatus.put(h.toStatus, h);
            }
        }

        String status = currentOrder.orderStatus != null ? currentOrder.orderStatus : "PENDING_APPROVAL";
        boolean isTerminalFailure = "REJECTED".equals(status) || "CANCELLED".equals(status)
                || "EXPIRED".equals(status) || "FAILED".equals(status);

        int currentIndex = resolveStepIndex(status);
        LayoutInflater inflater = LayoutInflater.from(this);

        for (int i = 0; i < MILESTONE_KEYS.length; i++) {
            String key = MILESTONE_KEYS[i];
            if (isTerminalFailure && i > Math.max(0, currentIndex) && !historyByStatus.containsKey(key)) {
                continue;
            }
            ItemTrackingStepBinding sb = ItemTrackingStepBinding.inflate(inflater, binding.containerVisualTimeline, false);
            sb.txtStepTitle.setText(MILESTONE_LABELS[i]);

            boolean completed = !isTerminalFailure && i < currentIndex;
            boolean isCurrent = !isTerminalFailure && i == currentIndex;

            OrderHistoryDto hist = historyByStatus.get(key);
            if ("PAYMENT_PROCESSING".equals(status) && "APPROVED_AWAITING_PAYMENT".equals(key)) {
                hist = historyByStatus.get("PAYMENT_PROCESSING") != null ? historyByStatus.get("PAYMENT_PROCESSING") : hist;
            }
            String realTimestamp = hist != null && hist.createdAt != null ? hist.createdAt
                    : ("PENDING_APPROVAL".equals(key) ? currentOrder.createdAt
                    : ("APPROVED_AWAITING_PAYMENT".equals(key) ? currentOrder.approvedAt : null));

            if (completed || (isCurrent && "DELIVERED".equals(key))) {
                sb.txtStepDot.setText("✓");
                sb.txtStepDot.setBackgroundResource(R.drawable.bg_badge_success);
                sb.txtStepDot.setTextColor(ContextCompat.getColor(this, R.color.eyestore_success));
                sb.txtStepTitle.setTextColor(ContextCompat.getColor(this, R.color.eyestore_obsidian));
                sb.txtStepSubtitle.setText(realTimestamp != null ? "Hoàn tất lúc " + realTimestamp : "Đã hoàn tất");
            } else if (isCurrent) {
                sb.txtStepDot.setText("●");
                sb.txtStepDot.setBackgroundResource(R.drawable.bg_pill_badge);
                sb.txtStepDot.setTextColor(ContextCompat.getColor(this, R.color.eyestore_amber));
                sb.txtStepTitle.setTextColor(ContextCompat.getColor(this, R.color.eyestore_sage));
                String sub = realTimestamp != null ? "Cập nhật: " + realTimestamp : "Đang ở bước này";
                if (hist != null && hist.note != null && !hist.note.isBlank()) {
                    sub += " • " + hist.note;
                }
                sb.txtStepSubtitle.setText(sub);
            } else if (isTerminalFailure && historyByStatus.containsKey(key)) {
                sb.txtStepDot.setText("✓");
                sb.txtStepDot.setBackgroundResource(R.drawable.bg_badge_neutral);
                sb.txtStepDot.setTextColor(ContextCompat.getColor(this, R.color.eyestore_muted));
                sb.txtStepSubtitle.setText(realTimestamp != null ? realTimestamp : "Đã qua");
            } else {
                sb.txtStepDot.setText("○");
                sb.txtStepDot.setBackgroundResource(R.drawable.bg_badge_neutral);
                sb.txtStepDot.setTextColor(ContextCompat.getColor(this, R.color.eyestore_muted));
                sb.txtStepTitle.setTextColor(ContextCompat.getColor(this, R.color.eyestore_muted));
                sb.txtStepSubtitle.setText("Chờ xử lý");
            }
            binding.containerVisualTimeline.addView(sb.getRoot());
        }

        if (isTerminalFailure) {
            ItemTrackingStepBinding failRow = ItemTrackingStepBinding.inflate(inflater, binding.containerVisualTimeline, false);
            failRow.txtStepDot.setText("!");
            failRow.txtStepDot.setBackgroundResource(R.drawable.bg_badge_danger);
            failRow.txtStepDot.setTextColor(ContextCompat.getColor(this, R.color.eyestore_danger));
            failRow.txtStepTitle.setText(OrderFlowRules.formatOrderStatusLabel(status));
            failRow.txtStepTitle.setTextColor(ContextCompat.getColor(this, R.color.eyestore_danger));
            OrderHistoryDto termHist = historyByStatus.get(status);
            StringBuilder failSub = new StringBuilder();
            if (currentOrder.rejectionReason != null && !currentOrder.rejectionReason.isBlank()) {
                failSub.append(currentOrder.rejectionReason);
            } else if (termHist != null && termHist.note != null && !termHist.note.isBlank()) {
                failSub.append(termHist.note);
            }
            if (termHist != null && termHist.createdAt != null) {
                if (failSub.length() > 0) failSub.append(" • ");
                failSub.append(termHist.createdAt);
            }
            failRow.txtStepSubtitle.setText(failSub.length() > 0 ? failSub.toString() : "Đơn đã kết thúc");
            binding.containerVisualTimeline.addView(failRow.getRoot());
        }
    }

    private int resolveStepIndex(String status) {
        return switch (status) {
            case "PENDING_APPROVAL" -> 0;
            case "APPROVED_AWAITING_PAYMENT", "PAYMENT_PROCESSING" -> 1;
            case "PAID" -> 2;
            case "PROCESSING" -> 3;
            case "SHIPPING" -> 4;
            case "DELIVERED" -> 5;
            default -> 0;
        };
    }

    private void renderOrder(OrderDto o) {
        currentOrder = o;
        pendingQrPayment = null;
        binding.txtTrackingCode.setText("Đơn hàng #" + (o.orderCode != null ? o.orderCode : o.id));

        StringBuilder statusSb = new StringBuilder();
        statusSb.append("Trạng thái: ").append(OrderFlowRules.formatOrderStatusLabel(o.orderStatus)).append("\n")
                .append("Thanh toán: ").append(OrderFlowRules.formatPaymentStatusLabel(o.paymentStatus))
                .append(" • ").append(OrderFlowRules.formatProviderLabel(o.intendedPaymentMethod)).append("\n");
        if (o.approvedByName != null && !o.approvedByName.isBlank()) {
            statusSb.append("Người duyệt: ").append(o.approvedByName);
            if (o.approvedAt != null) statusSb.append(" lúc ").append(o.approvedAt);
            statusSb.append("\n");
        }
        statusSb.append("Tạm tính: ").append(CurrencyUtils.formatVnd(o.subtotalAmount)).append("\n")
                .append("Phí vận chuyển: ").append(CurrencyUtils.formatVnd(o.shippingFee));
        if (o.shippingDiscount != null && o.shippingDiscount.compareTo(BigDecimal.ZERO) > 0) {
            statusSb.append(" (giảm -").append(CurrencyUtils.formatVnd(o.shippingDiscount)).append(")");
        }
        statusSb.append("\nTổng thanh toán: ").append(CurrencyUtils.formatVnd(o.totalAmount));
        if (o.reservationExpiresAt != null && OrderFlowRules.canCustomerPay(o.orderStatus)) {
            statusSb.append("\nHạn giữ tồn kho: ").append(o.reservationExpiresAt);
        }
        if (o.rejectionReason != null && !o.rejectionReason.isBlank()) {
            statusSb.append("\nLý do từ chối: ").append(o.rejectionReason);
        }
        if (o.payments != null && !o.payments.isEmpty()) {
            PaymentDto latest = o.payments.get(0);
            statusSb.append("\nGiao dịch gần nhất: ").append(OrderFlowRules.formatPaymentStatusLabel(latest.status));
            if (latest.qrReference != null) {
                statusSb.append("\nNội dung CK VietQR: ").append(latest.qrReference);
            }
            if (latest.bankTransactionRef != null) {
                statusSb.append("\nMã bút toán NH: ").append(latest.bankTransactionRef);
            }
            if (latest.confirmedByName != null) {
                statusSb.append("\nXác nhận bởi: ").append(latest.confirmedByName);
            }
            if ("BANK_TRANSFER_QR".equals(latest.provider) && "PENDING".equals(latest.status)) {
                pendingQrPayment = latest;
            }
        }
        binding.txtTrackingStatus.setText(statusSb.toString());

        boolean canPay = OrderFlowRules.canCustomerPay(o.orderStatus);
        binding.btnPayNow.setVisibility(canPay ? View.VISIBLE : View.GONE);
        binding.btnOpenQr.setVisibility(pendingQrPayment != null ? View.VISIBLE : View.GONE);

        boolean canCancel = OrderFlowRules.canCustomerCancel(o.orderStatus);
        binding.btnCancelOrder.setVisibility(canCancel ? View.VISIBLE : View.GONE);
        binding.btnCancelOrder.setEnabled(true);

        if (o.items != null && !o.items.isEmpty()) {
            StringBuilder itemsSb = new StringBuilder("Sản phẩm:\n");
            for (OrderDto.OrderItemDto item : o.items) {
                itemsSb.append("• ").append(item.productNameSnapshot)
                        .append(" ×").append(item.quantity)
                        .append(" (").append(item.lensOption).append(")")
                        .append(" — ").append(CurrencyUtils.formatVnd(item.lineTotal))
                        .append("\n");
            }
            binding.txtTrackingItems.setText(itemsSb.toString().trim());
            binding.txtTrackingItems.setVisibility(View.VISIBLE);
        } else {
            binding.txtTrackingItems.setVisibility(View.GONE);
        }

        if (o.shippingAddress != null || o.shipment != null) {
            StringBuilder shipSb = new StringBuilder("Giao hàng:\n");
            if (o.shippingAddress != null) {
                shipSb.append(o.shippingAddress.recipientName).append(" • ").append(o.shippingAddress.recipientPhone)
                        .append("\n").append(o.shippingAddress.streetAddress)
                        .append(", ").append(o.shippingAddress.ward)
                        .append(", ").append(o.shippingAddress.province);
            }
            if (o.shipment != null) {
                if (o.shipment.distanceKm != null) {
                    shipSb.append("\nKhoảng cách ước tính: ").append(o.shipment.distanceKm).append(" km");
                }
                if (o.shipment.trackingCode != null && !o.shipment.trackingCode.isBlank()) {
                    shipSb.append("\nMã vận đơn: ").append(o.shipment.trackingCode);
                }
            }
            binding.txtTrackingShipping.setText(shipSb.toString().trim());
            binding.txtTrackingShipping.setVisibility(View.VISIBLE);
        } else {
            binding.txtTrackingShipping.setVisibility(View.GONE);
        }
    }
}
