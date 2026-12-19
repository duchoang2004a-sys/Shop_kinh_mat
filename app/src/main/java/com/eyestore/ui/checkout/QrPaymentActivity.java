package com.eyestore.ui.checkout;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.View;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.eyestore.R;
import com.eyestore.core.constants.IntentKeys;
import com.eyestore.core.utils.CurrencyUtils;
import com.eyestore.data.model.PaymentDto;
import com.eyestore.data.repository.PaymentRepository;
import com.eyestore.data.repository.RepoCallback;
import com.eyestore.databinding.ActivityQrPaymentBinding;
import com.eyestore.domain.rules.OrderFlowRules;
import com.eyestore.domain.rules.QrCodeEncoder;
import com.eyestore.domain.rules.VietQrUtils;
import com.eyestore.ui.orders.OrderTrackingActivity;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

public class QrPaymentActivity extends AppCompatActivity {
    private ActivityQrPaymentBinding binding;
    private final PaymentRepository paymentRepository = new PaymentRepository();

    private String paymentId;
    private String orderId;
    private PaymentDto currentPayment;
    private Bitmap currentQrBitmap;
    private CountDownTimer expiryTimer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityQrPaymentBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        paymentId = getIntent() != null ? getIntent().getStringExtra(IntentKeys.EXTRA_PAYMENT_ID) : null;
        orderId = getIntent() != null ? getIntent().getStringExtra(IntentKeys.EXTRA_ORDER_ID) : null;

        if ((paymentId == null || paymentId.isBlank()) && (orderId == null || orderId.isBlank())) {
            Toast.makeText(this, "Thiếu thông tin giao dịch VietQR.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        binding.btnQrBack.setOnClickListener(v -> openOrderTracking());

        binding.btnCopyAccount.setOnClickListener(v -> {
            if (currentPayment != null && currentPayment.bankAccountNumber != null) {
                copyText("Số tài khoản", currentPayment.bankAccountNumber);
            }
        });

        binding.btnCopyAmount.setOnClickListener(v -> {
            if (currentPayment != null && currentPayment.amount != null) {
                String plainVnd = currentPayment.amount.setScale(0, RoundingMode.HALF_UP).toPlainString();
                copyText("Số tiền", plainVnd);
            }
        });

        binding.btnCopyContent.setOnClickListener(v -> {
            if (currentPayment != null && currentPayment.qrReference != null) {
                copyText("Nội dung chuyển khoản", currentPayment.qrReference);
            }
        });

        binding.btnSaveQrImage.setOnClickListener(v -> saveQrBitmapToGallery());
        binding.btnCheckQrStatus.setOnClickListener(v -> checkPaymentStatus());
        binding.btnRegenerateQr.setOnClickListener(v -> regenerateQr());

        loadPaymentDetail();
    }

    private void loadPaymentDetail() {
        binding.progressQr.setVisibility(View.VISIBLE);
        if (paymentId != null && !paymentId.isBlank()) {
            paymentRepository.getPayment(paymentId, new RepoCallback<>() {
                @Override
                public void onSuccess(PaymentDto data) {
                    runOnUiThread(() -> {
                        binding.progressQr.setVisibility(View.GONE);
                        if (data != null) renderPayment(data);
                    });
                }

                @Override
                public void onError(String errorCode, String message, boolean offline) {
                    runOnUiThread(() -> {
                        binding.progressQr.setVisibility(View.GONE);
                        binding.txtQrStatus.setText(message);
                    });
                }
            });
        } else {
            paymentRepository.getPaymentsByOrder(orderId, new RepoCallback<>() {
                @Override
                public void onSuccess(java.util.List<PaymentDto> list) {
                    runOnUiThread(() -> {
                        binding.progressQr.setVisibility(View.GONE);
                        if (list != null && !list.isEmpty()) {
                            for (PaymentDto p : list) {
                                if ("BANK_TRANSFER_QR".equals(p.provider)) {
                                    paymentId = p.id;
                                    renderPayment(p);
                                    return;
                                }
                            }
                            paymentId = list.get(0).id;
                            renderPayment(list.get(0));
                        }
                    });
                }

                @Override
                public void onError(String errorCode, String message, boolean offline) {
                    runOnUiThread(() -> {
                        binding.progressQr.setVisibility(View.GONE);
                        binding.txtQrStatus.setText(message);
                    });
                }
            });
        }
    }

    private void checkPaymentStatus() {
        if (paymentId == null) return;
        binding.progressQr.setVisibility(View.VISIBLE);
        binding.btnCheckQrStatus.setEnabled(false);
        paymentRepository.reconcilePayment(paymentId, new RepoCallback<>() {
            @Override
            public void onSuccess(PaymentDto data) {
                runOnUiThread(() -> {
                    binding.progressQr.setVisibility(View.GONE);
                    binding.btnCheckQrStatus.setEnabled(true);
                    if (data != null) {
                        renderPayment(data);
                        if ("PENDING".equals(data.status)) {
                            Toast.makeText(QrPaymentActivity.this,
                                    "Chưa nhận được đối soát thanh toán. Giao dịch vẫn đang ở trạng thái PENDING.",
                                    Toast.LENGTH_LONG).show();
                        }
                    }
                });
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {
                runOnUiThread(() -> {
                    binding.progressQr.setVisibility(View.GONE);
                    binding.btnCheckQrStatus.setEnabled(true);
                    Toast.makeText(QrPaymentActivity.this, message, Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private void regenerateQr() {
        if (currentPayment == null && orderId == null) return;
        String targetOrderId = currentPayment != null ? currentPayment.orderId : orderId;
        binding.progressQr.setVisibility(View.VISIBLE);
        binding.btnRegenerateQr.setEnabled(false);
        paymentRepository.createPayment(
                UUID.randomUUID().toString(),
                targetOrderId,
                "BANK_TRANSFER_QR",
                null,
                currentPayment != null ? currentPayment.amount : null,
                true,
                new RepoCallback<>() {
                    @Override
                    public void onSuccess(PaymentDto data) {
                        runOnUiThread(() -> {
                            binding.progressQr.setVisibility(View.GONE);
                            binding.btnRegenerateQr.setEnabled(true);
                            if (data != null) {
                                paymentId = data.id;
                                renderPayment(data);
                                Toast.makeText(QrPaymentActivity.this,
                                        "Đã tạo lại mã VietQR mới thành công.", Toast.LENGTH_SHORT).show();
                            }
                        });
                    }

                    @Override
                    public void onError(String errorCode, String message, boolean offline) {
                        runOnUiThread(() -> {
                            binding.progressQr.setVisibility(View.GONE);
                            binding.btnRegenerateQr.setEnabled(true);
                            Toast.makeText(QrPaymentActivity.this, message, Toast.LENGTH_LONG).show();
                        });
                    }
                }
        );
    }

    private void renderPayment(PaymentDto p) {
        currentPayment = p;
        orderId = p.orderId;

        String modeLabel = p.providerMode != null ? p.providerMode : "MANUAL_VERIFICATION";
        binding.txtQrModeBadge.setText("Chế độ xác thực: " + modeLabel
                + " • Quét/mở QR giữ PENDING cho tới khi webhook ngân hàng hoặc Seller/Admin xác nhận.");

        if (p.qrPayload != null && !p.qrPayload.isBlank()) {
            currentQrBitmap = generateQrBitmap(p.qrPayload, 700);
            if (currentQrBitmap != null) {
                binding.imgVietQr.setImageBitmap(currentQrBitmap);
            }
        }

        boolean crcOk = p.qrPayload != null && VietQrUtils.isValidEmvCoVietQr(p.qrPayload);
        StringBuilder details = new StringBuilder();
        details.append("Ngân hàng: ").append(nonNull(p.bankName))
                .append(" (BIN: ").append(nonNull(p.bankBin)).append(")\n")
                .append("Số tài khoản: ").append(nonNull(p.bankAccountNumber)).append("\n")
                .append("Chủ tài khoản: ").append(nonNull(p.bankAccountName)).append("\n")
                .append("Số tiền: ").append(CurrencyUtils.formatVnd(p.amount)).append("\n")
                .append("Nội dung chuyển khoản: ").append(nonNull(p.qrReference)).append("\n")
                .append("Mã đơn hàng: #").append(p.orderCode != null ? p.orderCode : p.orderId).append("\n")
                .append("Thời gian tạo QR: ").append(nonNull(p.createdAt)).append("\n")
                .append("Hạn mã QR: ").append(nonNull(p.qrExpiresAt)).append("\n")
                .append("Chuẩn EMVCo CRC16: ").append(crcOk ? "Hợp lệ" : "Không xác định");
        binding.txtQrBankDetails.setText(details.toString());

        if (OrderFlowRules.isPaymentConfirmed(p.status)) {
            stopCountdown();
            binding.txtQrCountdown.setTextColor(getColor(R.color.eyestore_success));
            binding.txtQrCountdown.setText("ĐÃ XÁC NHẬN THANH TOÁN THÀNH CÔNG");
            binding.txtQrStatus.setText("Trạng thái: " + OrderFlowRules.formatPaymentStatusLabel(p.status)
                    + (p.confirmedByName != null ? "\nNgười xác nhận: " + p.confirmedByName : "")
                    + (p.bankTransactionRef != null ? "\nMã bút toán NH: " + p.bankTransactionRef : ""));
            binding.btnRegenerateQr.setVisibility(View.GONE);
        } else if ("FAILED".equals(p.status)) {
            stopCountdown();
            binding.txtQrCountdown.setTextColor(getColor(R.color.eyestore_danger));
            binding.txtQrCountdown.setText("MÃ QR ĐÃ HẾT HẠN / THẤT BẠI");
            binding.txtQrStatus.setText("Lý do: " + (p.failureReason != null ? p.failureReason : "Giao dịch không thành công.")
                    + "\nHãy nhấn \"Tạo lại mã QR mới\".");
            binding.btnRegenerateQr.setVisibility(View.VISIBLE);
        } else {
            binding.txtQrStatus.setText("Trạng thái hiện tại: " + OrderFlowRules.formatPaymentStatusLabel(p.status)
                    + "\nSau khi chuyển khoản đúng số tiền & nội dung, bấm \"Kiểm tra trạng thái thanh toán\".");
            binding.btnRegenerateQr.setVisibility(View.VISIBLE);
            startCountdown(p.qrExpiresAt);
        }
    }

    private void startCountdown(String isoExpiresAt) {
        stopCountdown();
        if (isoExpiresAt == null || isoExpiresAt.isBlank()) {
            binding.txtQrCountdown.setText("Mã QR đang chờ thanh toán (PENDING)");
            return;
        }
        try {
            long millisLeft = Instant.parse(isoExpiresAt).toEpochMilli() - System.currentTimeMillis();
            if (millisLeft <= 0) {
                binding.txtQrCountdown.setTextColor(getColor(R.color.eyestore_danger));
                binding.txtQrCountdown.setText("Mã QR đã hết hạn — Vui lòng tạo lại mã QR mới.");
                return;
            }
            binding.txtQrCountdown.setTextColor(getColor(R.color.eyestore_sage));
            expiryTimer = new CountDownTimer(millisLeft, 1000) {
                @Override
                public void onTick(long left) {
                    long sec = left / 1000;
                    long min = sec / 60;
                    long rem = sec % 60;
                    binding.txtQrCountdown.setText(String.format(Locale.US,
                            "Hiệu lực QR còn: %02d:%02d", min, rem));
                }

                @Override
                public void onFinish() {
                    binding.txtQrCountdown.setTextColor(getColor(R.color.eyestore_danger));
                    binding.txtQrCountdown.setText("Mã QR đã hết hạn — Hãy tạo lại mã QR mới.");
                }
            }.start();
        } catch (Exception e) {
            binding.txtQrCountdown.setText("Hết hạn lúc: " + isoExpiresAt);
        }
    }

    private void stopCountdown() {
        if (expiryTimer != null) {
            expiryTimer.cancel();
            expiryTimer = null;
        }
    }

    private Bitmap generateQrBitmap(String content, int targetSizePx) {
        try {
            boolean[][] modules = QrCodeEncoder.encodeByteModeM(content);
            int n = modules.length;
            int quietZone = 2;
            int grid = n + quietZone * 2;
            int scale = Math.max(4, targetSizePx / grid);
            int bmpSize = grid * scale;

            int[] pixels = new int[bmpSize * bmpSize];
            java.util.Arrays.fill(pixels, Color.WHITE);
            for (int r = 0; r < n; r++) {
                for (int c = 0; c < n; c++) {
                    if (modules[r][c]) {
                        int startY = (r + quietZone) * scale;
                        int startX = (c + quietZone) * scale;
                        for (int dy = 0; dy < scale; dy++) {
                            int rowOffset = (startY + dy) * bmpSize + startX;
                            java.util.Arrays.fill(pixels, rowOffset, rowOffset + scale, Color.BLACK);
                        }
                    }
                }
            }
            Bitmap bmp = Bitmap.createBitmap(bmpSize, bmpSize, Bitmap.Config.RGB_565);
            bmp.setPixels(pixels, 0, bmpSize, 0, 0, bmpSize, bmpSize);
            return bmp;
        } catch (Exception e) {
            return null;
        }
    }

    private void saveQrBitmapToGallery() {
        if (currentQrBitmap == null) {
            Toast.makeText(this, "Chưa có ảnh QR để lưu.", Toast.LENGTH_SHORT).show();
            return;
        }
        String fileName = "EyeStore_VietQR_" + System.currentTimeMillis() + ".png";
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Images.Media.DISPLAY_NAME, fileName);
                values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
                values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/EyeStore");
                Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
                if (uri != null) {
                    try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                        if (os != null) currentQrBitmap.compress(Bitmap.CompressFormat.PNG, 100, os);
                    }
                    Toast.makeText(this, "Đã lưu mã VietQR vào Thư viện ảnh (" + fileName + ").", Toast.LENGTH_LONG).show();
                    return;
                }
            }
            File dir = getExternalFilesDir(Environment.DIRECTORY_PICTURES);
            if (dir != null && (dir.exists() || dir.mkdirs())) {
                File out = new File(dir, fileName);
                try (FileOutputStream fos = new FileOutputStream(out)) {
                    currentQrBitmap.compress(Bitmap.CompressFormat.PNG, 100, fos);
                }
                Toast.makeText(this, "Đã lưu mã QR tại: " + out.getAbsolutePath(), Toast.LENGTH_LONG).show();
            }
        } catch (Exception e) {
            Toast.makeText(this, "Không thể lưu ảnh QR: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void copyText(String label, String value) {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText(label, value));
            Toast.makeText(this, "Đã sao chép " + label + ": " + value, Toast.LENGTH_SHORT).show();
        }
    }

    private void openOrderTracking() {
        if (orderId != null && !orderId.isBlank()) {
            Intent track = new Intent(this, OrderTrackingActivity.class);
            track.putExtra(IntentKeys.EXTRA_ORDER_ID, orderId);
            track.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(track);
        }
        finish();
    }

    private static String nonNull(String s) {
        return s != null ? s : "-";
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopCountdown();
    }
}
