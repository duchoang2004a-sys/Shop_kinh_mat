package com.eyestore.ui.seller;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.eyestore.core.constants.IntentKeys;
import com.eyestore.core.constants.RoleConstants;
import com.eyestore.core.network.SessionManager;
import com.eyestore.core.utils.CurrencyUtils;
import com.eyestore.data.model.OrderDto;
import com.eyestore.data.model.OrderHistoryDto;
import com.eyestore.data.model.PaymentDto;
import com.eyestore.data.repository.OrderRepository;
import com.eyestore.data.repository.PaymentRepository;
import com.eyestore.data.repository.RepoCallback;
import com.eyestore.databinding.ActivitySellerOrderDetailBinding;
import com.eyestore.domain.rules.OrderFlowRules;
import com.eyestore.ui.checkout.QrPaymentActivity;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

public class SellerOrderDetailActivity extends AppCompatActivity {
    private ActivitySellerOrderDetailBinding binding;
    private final OrderRepository orderRepository = new OrderRepository();
    private final PaymentRepository paymentRepository = new PaymentRepository();
    private String orderId;
    private OrderDto currentOrder;
    private PaymentDto pendingBankQrPayment;
    private boolean actionInFlight = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String role = SessionManager.getInstance(this).getPrimaryRole();
        if (!RoleConstants.SELLER.equals(role) && !RoleConstants.SUPER_ADMIN.equals(role)) {
            finish();
            return;
        }

        binding = ActivitySellerOrderDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        orderId = getIntent() != null ? getIntent().getStringExtra(IntentKeys.EXTRA_ORDER_ID) : null;
        if (orderId == null || orderId.isBlank()) {
            Toast.makeText(this, "Thiếu mã đơn hàng.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        binding.btnSellerDetailBack.setOnClickListener(v -> finish());
        binding.btnDetailApprove.setOnClickListener(v -> approveOrder());
        binding.btnDetailReject.setOnClickListener(v -> promptRejectOrder());
        binding.btnDetailAdvance.setOnClickListener(v -> advanceOrder());
        binding.btnConfirmBankTransfer.setOnClickListener(v -> promptManualBankConfirm());
        binding.btnSellerViewQr.setOnClickListener(v -> {
            if (pendingBankQrPayment != null) {
                Intent qr = new Intent(this, QrPaymentActivity.class);
                qr.putExtra(IntentKeys.EXTRA_PAYMENT_ID, pendingBankQrPayment.id);
                qr.putExtra(IntentKeys.EXTRA_ORDER_ID, orderId);
                startActivity(qr);
            }
        });

        loadOrder();
    }

    private void loadOrder() {
        binding.progressSellerDetail.setVisibility(View.VISIBLE);
        orderRepository.getOrderDetail(orderId, new RepoCallback<>() {
            @Override
            public void onSuccess(OrderDto data) {
                runOnUiThread(() -> {
                    binding.progressSellerDetail.setVisibility(View.GONE);
                    binding.txtSellerDetailError.setVisibility(View.GONE);
                    if (data != null) renderOrder(data);
                });
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {
                runOnUiThread(() -> {
                    binding.progressSellerDetail.setVisibility(View.GONE);
                    binding.txtSellerDetailError.setText(message);
                    binding.txtSellerDetailError.setVisibility(View.VISIBLE);
                });
            }
        });

        orderRepository.getOrderHistory(orderId, new RepoCallback<>() {
            @Override
            public void onSuccess(List<OrderHistoryDto> data) {
                runOnUiThread(() -> {
                    if (data == null || data.isEmpty()) return;
                    StringBuilder sb = new StringBuilder("Lịch sử trạng thái:\n");
                    for (OrderHistoryDto h : data) {
                        sb.append("• ").append(OrderFlowRules.formatOrderStatusLabel(h.toStatus))
                                .append(" (").append(h.toStatus).append(")");
                        if (h.note != null && !h.note.isBlank()) sb.append(" — ").append(h.note);
                        sb.append("\n");
                    }
                    binding.txtSellerDetailTimeline.setText(sb.toString().trim());
                });
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {}
        });
    }

    private void renderOrder(OrderDto o) {
        currentOrder = o;
        pendingBankQrPayment = null;
        binding.txtSellerDetailCode.setText("Chi tiết đơn #" + (o.orderCode != null ? o.orderCode : o.id));

        StringBuilder summary = new StringBuilder();
        summary.append("Trạng thái đơn: ").append(OrderFlowRules.formatOrderStatusLabel(o.orderStatus))
                .append(" (").append(o.orderStatus).append(")\n")
                .append("Thanh toán: ").append(OrderFlowRules.formatPaymentStatusLabel(o.paymentStatus))
                .append(" • ").append(OrderFlowRules.formatProviderLabel(o.intendedPaymentMethod)).append("\n");
        if (o.approvedByName != null && !o.approvedByName.isBlank()) {
            summary.append("Người duyệt: ").append(o.approvedByName);
            if (o.approvedAt != null) summary.append(" lúc ").append(o.approvedAt);
            summary.append("\n");
        }
        summary.append("Tạm tính: ").append(CurrencyUtils.formatVnd(o.subtotalAmount)).append("\n")
                .append("Phí vận chuyển: ").append(CurrencyUtils.formatVnd(o.shippingFee));
        if (o.shippingDiscount != null && o.shippingDiscount.compareTo(BigDecimal.ZERO) > 0) {
            summary.append(" (giảm -").append(CurrencyUtils.formatVnd(o.shippingDiscount)).append(")");
        }
        summary.append("\nTổng cộng: ").append(CurrencyUtils.formatVnd(o.totalAmount));
        if (o.reservationExpiresAt != null) {
            summary.append("\nHạn giữ hàng: ").append(o.reservationExpiresAt);
        }
        if (o.rejectionReason != null && !o.rejectionReason.isBlank()) {
            summary.append("\nLý do từ chối: ").append(o.rejectionReason);
        }
        binding.txtSellerDetailSummary.setText(summary.toString());

        if (o.payments != null && !o.payments.isEmpty()) {
            PaymentDto latest = o.payments.get(0);
            StringBuilder paySb = new StringBuilder("Theo dõi giao dịch thanh toán:\n");
            paySb.append("Phương thức: ").append(OrderFlowRules.formatProviderLabel(latest.provider))
                    .append(" [").append(latest.providerMode != null ? latest.providerMode : "SANDBOX").append("]\n")
                    .append("Trạng thái: ").append(OrderFlowRules.formatPaymentStatusLabel(latest.status))
                    .append(" • Số tiền: ").append(CurrencyUtils.formatVnd(latest.amount));
            if (latest.qrReference != null) {
                paySb.append("\nNội dung CK VietQR: ").append(latest.qrReference);
            }
            if (latest.bankAccountNumber != null) {
                paySb.append("\nTK nhận: ").append(latest.bankName).append(" - ").append(latest.bankAccountNumber);
            }
            if (latest.bankTransactionRef != null) {
                paySb.append("\nMã bút toán NH: ").append(latest.bankTransactionRef);
            }
            if (latest.confirmedByName != null) {
                paySb.append("\nXác nhận bởi: ").append(latest.confirmedByName)
                        .append(latest.confirmedAt != null ? " lúc " + latest.confirmedAt : "");
            }
            if (latest.reviewRequired) {
                paySb.append("\n⚠ CẢNH BÁO BẤT THƯỜNG: ").append(latest.anomalyReason);
            }
            binding.txtSellerDetailPayment.setText(paySb.toString());
            binding.txtSellerDetailPayment.setVisibility(View.VISIBLE);

            if ("BANK_TRANSFER_QR".equals(latest.provider) && "PENDING".equals(latest.status)) {
                pendingBankQrPayment = latest;
            }
        } else {
            binding.txtSellerDetailPayment.setVisibility(View.GONE);
        }

        binding.layoutSellerBankQrActions.setVisibility(pendingBankQrPayment != null ? View.VISIBLE : View.GONE);

        if (o.items != null && !o.items.isEmpty()) {
            StringBuilder itemsSb = new StringBuilder("Sản phẩm đặt mua (đang giữ tồn kho):\n");
            for (OrderDto.OrderItemDto item : o.items) {
                itemsSb.append("• ").append(item.productNameSnapshot)
                        .append(" [SKU: ").append(item.skuSnapshot).append("]")
                        .append("\n  Tròng: ").append(item.lensOption)
                        .append(" • SL: ").append(item.quantity)
                        .append(" • Thành tiền: ").append(CurrencyUtils.formatVnd(item.lineTotal))
                        .append("\n");
            }
            binding.txtSellerDetailItems.setText(itemsSb.toString().trim());
        } else {
            binding.txtSellerDetailItems.setText("Chưa có dữ liệu chi tiết sản phẩm.");
        }

        if (o.shippingAddress != null) {
            StringBuilder shipSb = new StringBuilder("Địa chỉ giao hàng:\n");
            shipSb.append(o.shippingAddress.recipientName).append(" — ").append(o.shippingAddress.recipientPhone)
                    .append("\nEmail: ").append(o.shippingAddress.recipientEmail)
                    .append("\n").append(o.shippingAddress.streetAddress)
                    .append(", ").append(o.shippingAddress.ward);
            if (o.shippingAddress.district != null && !o.shippingAddress.district.isBlank()) {
                shipSb.append(", ").append(o.shippingAddress.district);
            }
            shipSb.append(", ").append(o.shippingAddress.province);
            if (o.shipment != null && o.shipment.trackingCode != null) {
                shipSb.append("\nMã vận đơn: ").append(o.shipment.trackingCode)
                        .append(" (").append(o.shipment.shipmentStatus).append(")");
            }
            binding.txtSellerDetailShipping.setText(shipSb.toString());
        } else {
            binding.txtSellerDetailShipping.setText("Chưa có thông tin địa chỉ giao hàng.");
        }

        boolean pending = OrderFlowRules.canSellerApproveOrReject(o.orderStatus);
        binding.layoutSellerDetailApproval.setVisibility(pending ? View.VISIBLE : View.GONE);

        String nextStatus = OrderFlowRules.nextFulfillmentStatus(o.orderStatus);
        if (nextStatus != null) {
            binding.btnDetailAdvance.setVisibility(View.VISIBLE);
            String label = switch (nextStatus) {
                case "PROCESSING" -> "Chuyển sang Đang đóng gói (PROCESSING)";
                case "SHIPPING" -> "Bắt đầu giao hàng (SHIPPING)";
                default -> "Xác nhận đã giao (DELIVERED)";
            };
            binding.btnDetailAdvance.setText(label);
        } else {
            binding.btnDetailAdvance.setVisibility(View.GONE);
        }
    }

    private void promptManualBankConfirm() {
        if (actionInFlight || pendingBankQrPayment == null) return;
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(40, 20, 40, 10);

        EditText edtBankRef = new EditText(this);
        edtBankRef.setHint("Mã bút toán / FT ngân hàng (Bắt buộc, VD: FT261206001)");
        EditText edtAmount = new EditText(this);
        edtAmount.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        edtAmount.setHint("Số tiền thực nhận (VND)");
        if (pendingBankQrPayment.amount != null) {
            edtAmount.setText(pendingBankQrPayment.amount.setScale(0, RoundingMode.HALF_UP).toPlainString());
        }
        EditText edtNote = new EditText(this);
        edtNote.setHint("Ghi chú kiểm tra sao kê (Bắt buộc >= 3 ký tự, VD: Đã khớp sao kê)");

        form.addView(edtBankRef);
        form.addView(edtAmount);
        form.addView(edtNote);

        new AlertDialog.Builder(this)
                .setTitle("Xác nhận chuyển khoản VietQR")
                .setMessage("Nội dung CK: " + pendingBankQrPayment.qrReference
                        + "\nSố tiền yêu cầu: " + CurrencyUtils.formatVnd(pendingBankQrPayment.amount))
                .setView(form)
                .setPositiveButton("Xác nhận ĐÃ NHẬN TIỀN", (d, w) -> {
                    String ref = edtBankRef.getText().toString().trim();
                    String amtRaw = edtAmount.getText().toString().trim();
                    String note = edtNote.getText().toString().trim();
                    if (ref.length() < 3) {
                        Toast.makeText(this, "Vui lòng nhập mã bút toán / FT ngân hàng (>= 3 ký tự).",
                                Toast.LENGTH_LONG).show();
                        return;
                    }
                    if (note.length() < 3) {
                        Toast.makeText(this, "Bắt buộc nhập ghi chú kiểm tra sao kê (>= 3 ký tự).",
                                Toast.LENGTH_LONG).show();
                        return;
                    }
                    BigDecimal verifiedAmount;
                    try {
                        verifiedAmount = new BigDecimal(amtRaw);
                    } catch (NumberFormatException ex) {
                        Toast.makeText(this, "Số tiền thực nhận không hợp lệ.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    setActionBusy(true);
                    paymentRepository.confirmManualBankTransfer(
                            pendingBankQrPayment.id, ref, verifiedAmount, note,
                            new RepoCallback<>() {
                                @Override
                                public void onSuccess(PaymentDto data) {
                                    runOnUiThread(() -> {
                                        setActionBusy(false);
                                        Toast.makeText(SellerOrderDetailActivity.this,
                                                "Đã xác nhận chuyển khoản thành công & ghi nhận Audit Log.",
                                                Toast.LENGTH_LONG).show();
                                        loadOrder();
                                    });
                                }

                                @Override
                                public void onError(String errorCode, String message, boolean offline) {
                                    runOnUiThread(() -> {
                                        setActionBusy(false);
                                        binding.txtSellerDetailError.setText(message);
                                        binding.txtSellerDetailError.setVisibility(View.VISIBLE);
                                        Toast.makeText(SellerOrderDetailActivity.this, message, Toast.LENGTH_LONG).show();
                                    });
                                }
                            });
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void approveOrder() {
        if (actionInFlight || currentOrder == null) return;
        setActionBusy(true);
        orderRepository.approveOrder(orderId, new RepoCallback<>() {
            @Override
            public void onSuccess(OrderDto data) {
                runOnUiThread(() -> {
                    setActionBusy(false);
                    Toast.makeText(SellerOrderDetailActivity.this,
                            "Đã duyệt đơn #" + data.orderCode, Toast.LENGTH_SHORT).show();
                    loadOrder();
                });
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {
                runOnUiThread(() -> {
                    setActionBusy(false);
                    binding.txtSellerDetailError.setText(message);
                    binding.txtSellerDetailError.setVisibility(View.VISIBLE);
                });
            }
        });
    }

    private void promptRejectOrder() {
        if (actionInFlight || currentOrder == null) return;
        EditText reasonInput = new EditText(this);
        reasonInput.setHint("Nhập lý do từ chối");
        new AlertDialog.Builder(this)
                .setTitle("Từ chối đơn #" + currentOrder.orderCode)
                .setView(reasonInput)
                .setPositiveButton("Xác nhận từ chối", (d, w) -> {
                    String reason = reasonInput.getText().toString().trim();
                    if (reason.isEmpty()) {
                        Toast.makeText(this, "Vui lòng nhập lý do từ chối.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    setActionBusy(true);
                    orderRepository.rejectOrder(orderId, reason, new RepoCallback<>() {
                        @Override
                        public void onSuccess(OrderDto data) {
                            runOnUiThread(() -> {
                                setActionBusy(false);
                                Toast.makeText(SellerOrderDetailActivity.this,
                                        "Đã từ chối đơn và hoàn tồn kho.", Toast.LENGTH_SHORT).show();
                                loadOrder();
                            });
                        }

                        @Override
                        public void onError(String errorCode, String message, boolean offline) {
                            runOnUiThread(() -> {
                                setActionBusy(false);
                                binding.txtSellerDetailError.setText(message);
                                binding.txtSellerDetailError.setVisibility(View.VISIBLE);
                            });
                        }
                    });
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void advanceOrder() {
        if (actionInFlight || currentOrder == null) return;
        String nextStatus = OrderFlowRules.nextFulfillmentStatus(currentOrder.orderStatus);
        if (nextStatus == null) return;
        setActionBusy(true);
        orderRepository.advanceFulfillment(orderId, nextStatus, new RepoCallback<>() {
            @Override
            public void onSuccess(OrderDto data) {
                runOnUiThread(() -> {
                    setActionBusy(false);
                    Toast.makeText(SellerOrderDetailActivity.this,
                            "Đã cập nhật -> " + data.orderStatus, Toast.LENGTH_SHORT).show();
                    loadOrder();
                });
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {
                runOnUiThread(() -> {
                    setActionBusy(false);
                    binding.txtSellerDetailError.setText(message);
                    binding.txtSellerDetailError.setVisibility(View.VISIBLE);
                });
            }
        });
    }

    private void setActionBusy(boolean busy) {
        actionInFlight = busy;
        binding.progressSellerDetail.setVisibility(busy ? View.VISIBLE : View.GONE);
        binding.btnDetailApprove.setEnabled(!busy);
        binding.btnDetailReject.setEnabled(!busy);
        binding.btnDetailAdvance.setEnabled(!busy);
        binding.btnConfirmBankTransfer.setEnabled(!busy);
    }
}
