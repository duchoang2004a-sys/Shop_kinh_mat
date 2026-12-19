package com.eyestore.ui.checkout;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.eyestore.R;
import com.eyestore.core.constants.IntentKeys;
import com.eyestore.core.utils.CurrencyUtils;
import com.eyestore.data.model.OrderDto;
import com.eyestore.data.model.PaymentDto;
import com.eyestore.data.repository.OrderRepository;
import com.eyestore.data.repository.PaymentRepository;
import com.eyestore.data.repository.RepoCallback;
import com.eyestore.databinding.ActivityPaymentSelectionBinding;
import com.eyestore.domain.rules.OrderFlowRules;
import com.eyestore.navigation.RoleNavigator;
import com.eyestore.ui.orders.OrderTrackingActivity;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public class PaymentSelectionActivity extends AppCompatActivity {
    private ActivityPaymentSelectionBinding binding;
    private final PaymentRepository paymentRepository = new PaymentRepository();
    private final OrderRepository orderRepository = new OrderRepository();

    private String orderId;
    private String provider = "GOOGLE_PAY_TEST";
    private String lastPaymentId;
    private PaymentDto latestPayment;
    private String idempotencyKey = UUID.randomUUID().toString();
    private boolean requestInFlight = false;
    private boolean canPayOrder = true;
    private OrderDto loadedOrder;
    private PaymentDto.PaymentConfigDto paymentConfig;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityPaymentSelectionBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        orderId = getIntent() != null ? getIntent().getStringExtra(IntentKeys.EXTRA_ORDER_ID) : null;
        if (orderId == null || orderId.isBlank()) {
            Toast.makeText(this, "Thiếu thông tin đơn hàng.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        provider = OrderFlowRules.normalizePaymentProvider(getIntent().getStringExtra("provider"));
        String amountStr = getIntent().getStringExtra("amount");
        BigDecimal initialAmount = BigDecimal.ZERO;
        try {
            if (amountStr != null && !amountStr.isBlank()) initialAmount = new BigDecimal(amountStr);
        } catch (NumberFormatException ignored) {}

        selectRadioForProvider(provider);
        updateProviderUi();
        binding.txtPaymentOrderInfo.setText("Mã đơn: " + orderId
                + "\nSố tiền: " + CurrencyUtils.formatVnd(initialAmount));

        binding.radioPaymentProvider.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.rb_pay_bank_qr) provider = "BANK_TRANSFER_QR";
            else if (checkedId == R.id.rb_pay_visa) provider = "VISA_SANDBOX";
            else if (checkedId == R.id.rb_pay_cod) provider = "COD";
            else provider = "GOOGLE_PAY_TEST";
            idempotencyKey = UUID.randomUUID().toString();
            updateProviderUi();
        });

        binding.btnBackOrderDetail.setOnClickListener(v -> finish());
        binding.btnPaymentHome.setOnClickListener(v -> {
            RoleNavigator.navigateHome(this);
            finish();
        });

        binding.btnPaySuccess.setOnClickListener(v -> triggerPayment("SUCCESS"));
        binding.btnPayPending.setOnClickListener(v -> triggerPayment("TIMEOUT"));
        binding.btnPayCancel.setOnClickListener(v -> triggerPayment("CANCELLED"));
        binding.btnPayFail.setOnClickListener(v -> triggerPayment("DECLINED"));
        binding.btnReconcilePayment.setOnClickListener(v -> reconcile());
        binding.btnOpenPendingQr.setOnClickListener(v -> openQrActivity(lastPaymentId));

        binding.btnRetryPayment.setOnClickListener(v -> {
            idempotencyKey = UUID.randomUUID().toString();
            showPayReadyPanel("Sẵn sàng thử lại bằng " + OrderFlowRules.formatProviderLabel(provider));
        });

        binding.btnSwitchMethod.setOnClickListener(v -> {
            idempotencyKey = UUID.randomUUID().toString();
            showPayReadyPanel("Vui lòng chọn phương thức thanh toán khác rồi xác nhận.");
        });

        binding.btnViewPaidOrder.setOnClickListener(v -> {
            Intent track = new Intent(this, OrderTrackingActivity.class);
            track.putExtra(IntentKeys.EXTRA_ORDER_ID, orderId);
            track.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(track);
            finish();
        });

        binding.btnPaidGoHome.setOnClickListener(v -> {
            RoleNavigator.navigateHome(this);
            finish();
        });

        loadPaymentConfig();
        loadOrderAndExistingPayments();
    }

    private void loadPaymentConfig() {
        paymentRepository.getPaymentConfig(new RepoCallback<>() {
            @Override
            public void onSuccess(PaymentDto.PaymentConfigDto cfg) {
                runOnUiThread(() -> {
                    paymentConfig = cfg;
                    if (cfg == null) return;
                    binding.rbPayBankQr.setEnabled(cfg.bankQrAvailable);
                    binding.rbPayVisa.setEnabled(cfg.visaAvailable);
                    binding.rbPayGpay.setEnabled(cfg.googlePayAvailable);
                    binding.rbPayCod.setEnabled(cfg.codAvailable);
                    if (!cfg.googlePayAvailable) {
                        binding.rbPayGpay.setText("Google Pay (Không khả dụng)");
                    }
                    if (!cfg.bankQrAvailable) {
                        binding.rbPayBankQr.setText("Chuyển khoản QR Ngân hàng (Chưa cấu hình)");
                    } else if (cfg.bankName != null) {
                        binding.rbPayBankQr.setText("Chuyển khoản QR Ngân hàng (VietQR - " + cfg.bankName + ")");
                    }
                    updateProviderUi();
                });
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {}
        });
    }

    private void selectRadioForProvider(String p) {
        if ("BANK_TRANSFER_QR".equals(p)) {
            binding.rbPayBankQr.setChecked(true);
        } else if ("VISA_SANDBOX".equals(p)) {
            binding.rbPayVisa.setChecked(true);
        } else if ("COD".equals(p)) {
            binding.rbPayCod.setChecked(true);
        } else {
            binding.rbPayGpay.setChecked(true);
        }
    }

    private void updateProviderUi() {
        binding.txtPaymentHeader.setText("Thanh toán • " + OrderFlowRules.formatProviderLabel(provider));
        if ("BANK_TRANSFER_QR".equals(provider)) {
            binding.btnPaySuccess.setText("Tạo mã QR chuyển khoản (VietQR)");
            binding.btnPayPending.setVisibility(View.GONE);
            binding.btnPayCancel.setVisibility(View.GONE);
            binding.btnPayFail.setVisibility(View.GONE);
            String mode = paymentConfig != null && paymentConfig.bankQrMode != null
                    ? paymentConfig.bankQrMode : "MANUAL_VERIFICATION";
            binding.txtPaymentDisclaimer.setText("VietQR (" + mode
                    + "): Hiển thị mã QR chuẩn EMVCo. Giao dịch giữ trạng thái PENDING cho tới khi đối soát webhook hoặc Seller/Admin xác nhận.");
        } else if ("COD".equals(provider)) {
            binding.btnPaySuccess.setText("Xác nhận thanh toán COD");
            binding.btnPayPending.setVisibility(View.GONE);
            binding.btnPayCancel.setVisibility(View.GONE);
            binding.btnPayFail.setVisibility(View.GONE);
            binding.txtPaymentDisclaimer.setText("COD: Bạn sẽ thanh toán tiền mặt trực tiếp cho nhân viên giao hàng khi nhận kính.");
        } else if ("GOOGLE_PAY_TEST".equals(provider)) {
            binding.btnPaySuccess.setText("Thanh toán ngay (" + OrderFlowRules.formatProviderLabel(provider) + ")");
            binding.btnPayPending.setVisibility(View.VISIBLE);
            binding.btnPayCancel.setVisibility(View.VISIBLE);
            binding.btnPayFail.setVisibility(View.VISIBLE);
            binding.txtPaymentDisclaimer.setText("Google Pay Test Environment (SANDBOX): Hỗ trợ test Thành công, Hủy (Cancel), Pending và Thất bại.");
        } else {
            binding.btnPaySuccess.setText("Thanh toán ngay (" + OrderFlowRules.formatProviderLabel(provider) + ")");
            binding.btnPayPending.setVisibility(View.VISIBLE);
            binding.btnPayCancel.setVisibility(View.GONE);
            binding.btnPayFail.setVisibility(View.VISIBLE);
            binding.txtPaymentDisclaimer.setText("Visa Sandbox: Môi trường kiểm thử nội bộ — không bao giờ lưu số thẻ hay CVV.");
        }
    }

    private void loadOrderAndExistingPayments() {
        setBusy(true);
        orderRepository.getOrderDetail(orderId, new RepoCallback<>() {
            @Override
            public void onSuccess(OrderDto order) {
                runOnUiThread(() -> {
                    setBusy(false);
                    loadedOrder = order;
                    if (order != null) {
                        StringBuilder info = new StringBuilder();
                        info.append("Mã đơn: #").append(order.orderCode != null ? order.orderCode : order.id)
                                .append("\nTrạng thái đơn: ").append(OrderFlowRules.formatOrderStatusLabel(order.orderStatus))
                                .append("\nSố tiền cần thanh toán: ").append(CurrencyUtils.formatVnd(order.totalAmount));
                        if (order.approvedByName != null) {
                            info.append("\nNgười duyệt: ").append(order.approvedByName);
                        }
                        if (order.shippingAddress != null) {
                            info.append("\nNgười nhận: ").append(order.shippingAddress.recipientName)
                                    .append(" • ").append(order.shippingAddress.recipientPhone);
                        }
                        binding.txtPaymentOrderInfo.setText(info.toString());

                        canPayOrder = OrderFlowRules.canCustomerPay(order.orderStatus);
                        if (!canPayOrder) {
                            binding.layoutPayActions.setVisibility(View.GONE);
                            setProviderSelectionEnabled(false);
                            if (OrderFlowRules.isPaymentConfirmed(order.paymentStatus)
                                    || "PAID".equals(order.orderStatus)) {
                                showPaidPanel("Đơn hàng #" + order.orderCode + " đã được xác nhận thanh toán trước đó.");
                            } else {
                                showStatusText("Đơn hàng đang ở trạng thái \""
                                        + OrderFlowRules.formatOrderStatusLabel(order.orderStatus)
                                        + "\". Chỉ có thể thanh toán khi Người bán đã duyệt đơn.");
                            }
                            return;
                        }
                    }
                    checkExistingPendingPayment();
                });
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {
                runOnUiThread(() -> {
                    setBusy(false);
                    showStatusText(message);
                });
            }
        });
    }

    private void checkExistingPendingPayment() {
        if (loadedOrder != null && loadedOrder.payments != null) {
            inspectPaymentList(loadedOrder.payments);
            return;
        }
        paymentRepository.getPaymentsByOrder(orderId, new RepoCallback<>() {
            @Override
            public void onSuccess(List<PaymentDto> payments) {
                runOnUiThread(() -> inspectPaymentList(payments));
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {}
        });
    }

    private void inspectPaymentList(List<PaymentDto> payments) {
        if (payments == null || payments.isEmpty()) return;
        PaymentDto latest = payments.get(0);
        if ("PENDING".equals(latest.status)) {
            lastPaymentId = latest.id;
            latestPayment = latest;
            showPendingPanel(latest);
        }
    }

    private void triggerPayment(String simulateOutcome) {
        if (!canPayOrder || requestInFlight) return;
        setBusy(true);
        BigDecimal expectedAmount = loadedOrder != null ? loadedOrder.totalAmount : null;
        String outcomeArg = "BANK_TRANSFER_QR".equals(provider) ? null : simulateOutcome;

        paymentRepository.createPayment(idempotencyKey, orderId, provider, outcomeArg, expectedAmount, false,
                new RepoCallback<>() {
                    @Override
                    public void onSuccess(PaymentDto data) {
                        runOnUiThread(() -> {
                            setBusy(false);
                            if (data == null) return;
                            lastPaymentId = data.id;
                            latestPayment = data;
                            if ("BANK_TRANSFER_QR".equals(data.provider) && "PENDING".equals(data.status)) {
                                showPendingPanel(data);
                                openQrActivity(data.id);
                            } else if (OrderFlowRules.isPaymentConfirmed(data.status)) {
                                String summary = ("COD".equals(data.provider)
                                        ? "Đã xác nhận thanh toán COD thành công."
                                        : "Thanh toán thành công!")
                                        + "\nMã giao dịch: " + (data.providerTransactionId != null ? data.providerTransactionId : data.id)
                                        + "\nPhương thức: " + OrderFlowRules.formatProviderLabel(data.provider)
                                        + "\nSố tiền: " + CurrencyUtils.formatVnd(data.amount)
                                        + "\nTrạng thái: " + OrderFlowRules.formatPaymentStatusLabel(data.status);
                                showPaidPanel(summary);
                            } else if ("PENDING".equals(data.status)) {
                                showPendingPanel(data);
                            } else {
                                showFailedPanel(data);
                            }
                        });
                    }

                    @Override
                    public void onError(String errorCode, String message, boolean offline) {
                        runOnUiThread(() -> {
                            setBusy(false);
                            showStatusText(message);
                        });
                    }
                });
    }

    private void openQrActivity(String paymentIdToOpen) {
        Intent qr = new Intent(this, QrPaymentActivity.class);
        qr.putExtra(IntentKeys.EXTRA_PAYMENT_ID, paymentIdToOpen);
        qr.putExtra(IntentKeys.EXTRA_ORDER_ID, orderId);
        startActivity(qr);
    }

    private void reconcile() {
        if (lastPaymentId == null || requestInFlight) return;
        setBusy(true);
        paymentRepository.reconcilePayment(lastPaymentId, new RepoCallback<>() {
            @Override
            public void onSuccess(PaymentDto data) {
                runOnUiThread(() -> {
                    setBusy(false);
                    if (data == null) return;
                    latestPayment = data;
                    if (OrderFlowRules.isPaymentConfirmed(data.status)) {
                        showPaidPanel("Đối soát thành công! Thanh toán đã hoàn tất.\nMã giao dịch: "
                                + (data.providerTransactionId != null ? data.providerTransactionId : data.id)
                                + "\nSố tiền: " + CurrencyUtils.formatVnd(data.amount));
                    } else if ("PENDING".equals(data.status)) {
                        showPendingPanel(data);
                    } else {
                        showFailedPanel(data);
                    }
                });
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {
                runOnUiThread(() -> {
                    setBusy(false);
                    showStatusText(message);
                });
            }
        });
    }

    private void showPayReadyPanel(String message) {
        showStatusText(message);
        binding.layoutPayActions.setVisibility(View.VISIBLE);
        binding.layoutPendingActions.setVisibility(View.GONE);
        binding.layoutFailedActions.setVisibility(View.GONE);
        binding.layoutPaidActions.setVisibility(View.GONE);
        setProviderSelectionEnabled(true);
    }

    private void showPendingPanel(PaymentDto p) {
        boolean isBankQr = "BANK_TRANSFER_QR".equals(p.provider);
        String msg = (isBankQr
                ? "Mã VietQR đang chờ thanh toán & đối soát (PENDING)."
                : "Giao dịch đang chờ xác nhận (PENDING).")
                + "\nMã giao dịch: " + (p.providerTransactionId != null ? p.providerTransactionId : p.id)
                + (p.qrReference != null ? "\nNội dung CK: " + p.qrReference : "")
                + (p.createdAt != null ? "\nThời gian: " + p.createdAt : "");
        showStatusText(msg);
        binding.layoutPayActions.setVisibility(View.GONE);
        binding.layoutPendingActions.setVisibility(View.VISIBLE);
        binding.btnOpenPendingQr.setVisibility(isBankQr ? View.VISIBLE : View.GONE);
        binding.layoutFailedActions.setVisibility(View.GONE);
        binding.layoutPaidActions.setVisibility(View.GONE);
        setProviderSelectionEnabled(false);
    }

    private void showFailedPanel(PaymentDto p) {
        String msg = "Thanh toán thất bại (" + OrderFlowRules.formatProviderLabel(p.provider) + ")."
                + "\nLý do: " + (p.failureReason != null ? p.failureReason : "Giao dịch bị từ chối.")
                + "\nBạn có thể Thử lại, Đổi phương thức hoặc Quay lại chi tiết đơn hàng.";
        showStatusText(msg);
        binding.layoutPayActions.setVisibility(View.GONE);
        binding.layoutPendingActions.setVisibility(View.GONE);
        binding.layoutFailedActions.setVisibility(View.VISIBLE);
        binding.layoutPaidActions.setVisibility(View.GONE);
        setProviderSelectionEnabled(true);
    }

    private void showPaidPanel(String summary) {
        showStatusText(summary);
        binding.layoutPayActions.setVisibility(View.GONE);
        binding.layoutPendingActions.setVisibility(View.GONE);
        binding.layoutFailedActions.setVisibility(View.GONE);
        binding.layoutPaidActions.setVisibility(View.VISIBLE);
        setProviderSelectionEnabled(false);
    }

    private void showStatusText(String msg) {
        binding.txtPaymentStatus.setText(msg);
        binding.txtPaymentStatus.setVisibility(View.VISIBLE);
    }

    private void setProviderSelectionEnabled(boolean enabled) {
        binding.rbPayBankQr.setEnabled(enabled && (paymentConfig == null || paymentConfig.bankQrAvailable));
        binding.rbPayVisa.setEnabled(enabled && (paymentConfig == null || paymentConfig.visaAvailable));
        binding.rbPayGpay.setEnabled(enabled && (paymentConfig == null || paymentConfig.googlePayAvailable));
        binding.rbPayCod.setEnabled(enabled && (paymentConfig == null || paymentConfig.codAvailable));
    }

    private void setBusy(boolean busy) {
        requestInFlight = busy;
        binding.progressPayment.setVisibility(busy ? View.VISIBLE : View.GONE);
        binding.btnPaySuccess.setEnabled(!busy);
        binding.btnPayPending.setEnabled(!busy);
        binding.btnPayCancel.setEnabled(!busy);
        binding.btnPayFail.setEnabled(!busy);
        binding.btnReconcilePayment.setEnabled(!busy);
        binding.btnRetryPayment.setEnabled(!busy);
    }
}
