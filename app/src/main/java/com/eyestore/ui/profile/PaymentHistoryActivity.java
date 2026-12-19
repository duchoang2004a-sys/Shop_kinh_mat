package com.eyestore.ui.profile;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.eyestore.core.constants.IntentKeys;
import com.eyestore.core.network.SessionManager;
import com.eyestore.core.utils.CurrencyUtils;
import com.eyestore.data.model.PaymentDto;
import com.eyestore.data.repository.PaymentRepository;
import com.eyestore.data.repository.RepoCallback;
import com.eyestore.databinding.ActivityPaymentHistoryBinding;
import com.eyestore.databinding.ItemPaymentHistoryRowBinding;
import com.eyestore.domain.rules.OrderFlowRules;
import com.eyestore.ui.checkout.QrPaymentActivity;
import com.eyestore.ui.orders.OrderTrackingActivity;

import java.util.ArrayList;
import java.util.List;

public class PaymentHistoryActivity extends AppCompatActivity {
    private ActivityPaymentHistoryBinding binding;
    private final PaymentRepository paymentRepository = new PaymentRepository();
    private PaymentHistoryAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!SessionManager.getInstance(this).isLoggedIn()) {
            finish();
            return;
        }
        binding = ActivityPaymentHistoryBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        adapter = new PaymentHistoryAdapter(payment -> {
            if ("BANK_TRANSFER_QR".equals(payment.provider) && "PENDING".equals(payment.status)) {
                Intent qr = new Intent(this, QrPaymentActivity.class);
                qr.putExtra(IntentKeys.EXTRA_PAYMENT_ID, payment.id);
                qr.putExtra(IntentKeys.EXTRA_ORDER_ID, payment.orderId);
                startActivity(qr);
            } else {
                Intent track = new Intent(this, OrderTrackingActivity.class);
                track.putExtra(IntentKeys.EXTRA_ORDER_ID, payment.orderId);
                startActivity(track);
            }
        });
        binding.recyclerPayHist.setLayoutManager(new LinearLayoutManager(this));
        binding.recyclerPayHist.setAdapter(adapter);

        binding.btnPayHistBack.setOnClickListener(v -> finish());
        binding.btnPayHistRefresh.setOnClickListener(v -> loadPayments());
        loadPayments();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (binding != null) loadPayments();
    }

    private void loadPayments() {
        binding.progressPayHist.setVisibility(View.VISIBLE);
        paymentRepository.getMyPayments(new RepoCallback<>() {
            @Override
            public void onSuccess(List<PaymentDto> data) {
                runOnUiThread(() -> {
                    binding.progressPayHist.setVisibility(View.GONE);
                    if (data == null || data.isEmpty()) {
                        adapter.submitList(null);
                        binding.txtPayHistEmpty.setText("Chưa có giao dịch thanh toán nào được ghi nhận.");
                        binding.txtPayHistEmpty.setVisibility(View.VISIBLE);
                    } else {
                        binding.txtPayHistEmpty.setVisibility(View.GONE);
                        adapter.submitList(data);
                    }
                });
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {
                runOnUiThread(() -> {
                    binding.progressPayHist.setVisibility(View.GONE);
                    binding.txtPayHistEmpty.setText(message);
                    binding.txtPayHistEmpty.setVisibility(View.VISIBLE);
                });
            }
        });
    }

    private static class PaymentHistoryAdapter extends RecyclerView.Adapter<PaymentHistoryAdapter.VH> {
        interface OnPaymentClick {
            void onClick(PaymentDto payment);
        }

        private final List<PaymentDto> items = new ArrayList<>();
        private final OnPaymentClick listener;

        PaymentHistoryAdapter(OnPaymentClick listener) {
            this.listener = listener;
        }

        void submitList(List<PaymentDto> list) {
            items.clear();
            if (list != null) items.addAll(list);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemPaymentHistoryRowBinding.inflate(
                    LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            PaymentDto p = items.get(position);
            String txRef = p.providerTransactionId != null && !p.providerTransactionId.isBlank()
                    ? p.providerTransactionId : p.id;
            String orderDisplay = p.orderCode != null ? "#" + p.orderCode : p.orderId;
            holder.rowBinding.txtPayHistHeader.setText(
                    orderDisplay + " • " + CurrencyUtils.formatVnd(p.amount));

            StringBuilder statusSb = new StringBuilder();
            statusSb.append(OrderFlowRules.formatPaymentStatusLabel(p.status))
                    .append(" (").append(p.status).append(")")
                    .append(" — ").append(OrderFlowRules.formatProviderLabel(p.provider));
            if (p.providerMode != null && !p.providerMode.isBlank()) {
                statusSb.append(" [").append(p.providerMode).append("]");
            }
            if (p.refundStatus != null && !p.refundStatus.isBlank()) {
                statusSb.append(" • Hoàn tiền: ").append(p.refundStatus);
            }
            holder.rowBinding.txtPayHistStatus.setText(statusSb.toString());

            StringBuilder meta = new StringBuilder();
            meta.append("Mã GD: ").append(txRef)
                    .append("\nThời gian tạo: ").append(p.createdAt != null ? p.createdAt : "-");
            if (p.confirmedAt != null) {
                meta.append("\nXác nhận lúc: ").append(p.confirmedAt);
            }
            if (p.confirmedByName != null && !p.confirmedByName.isBlank()) {
                meta.append(" bởi ").append(p.confirmedByName);
            }
            if (p.bankTransactionRef != null && !p.bankTransactionRef.isBlank()) {
                meta.append("\nBút toán ngân hàng: ").append(p.bankTransactionRef);
            }
            if (p.qrReference != null && !p.qrReference.isBlank()) {
                meta.append("\nNội dung VietQR: ").append(p.qrReference);
            }
            if (p.failureReason != null && !p.failureReason.isBlank()) {
                meta.append("\nGhi chú/Lỗi: ").append(p.failureReason);
            }
            if ("BANK_TRANSFER_QR".equals(p.provider) && "PENDING".equals(p.status)) {
                meta.append("\n→ Nhấn để mở lại mã VietQR chuyển khoản");
            }
            holder.rowBinding.txtPayHistMeta.setText(meta.toString());
            holder.rowBinding.getRoot().setOnClickListener(v -> listener.onClick(p));
        }

        @Override
        public int getItemCount() { return items.size(); }

        static class VH extends RecyclerView.ViewHolder {
            final ItemPaymentHistoryRowBinding rowBinding;
            VH(ItemPaymentHistoryRowBinding rowBinding) {
                super(rowBinding.getRoot());
                this.rowBinding = rowBinding;
            }
        }
    }
}
