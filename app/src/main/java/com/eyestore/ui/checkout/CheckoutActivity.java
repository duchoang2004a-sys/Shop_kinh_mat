package com.eyestore.ui.checkout;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import com.eyestore.core.constants.IntentKeys;
import com.eyestore.core.network.SessionManager;
import com.eyestore.core.utils.CurrencyUtils;
import com.eyestore.data.model.AddressDto;
import com.eyestore.data.model.CartItemDto;
import com.eyestore.data.model.OrderDto;
import com.eyestore.data.model.PaymentDto;
import com.eyestore.data.model.ShippingQuoteDto;
import com.eyestore.databinding.ActivityCheckoutBinding;
import com.eyestore.domain.rules.VietnamAddressCatalog;
import com.eyestore.ui.common.UiState;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class CheckoutActivity extends AppCompatActivity {
    private ActivityCheckoutBinding binding;
    private CheckoutViewModel viewModel;

    private String selectedProvinceCode = "79";
    private String selectedWardCode = "79_01";
    private Double selectedLat = 10.7769;
    private Double selectedLng = 106.7009;
    private boolean appliedDefaultSavedAddress = false;

    private List<CartItemDto> checkoutItems;
    private List<AddressDto> savedAddresses = new ArrayList<>();
    private BigDecimal currentSubtotal = BigDecimal.ZERO;
    private BigDecimal currentShippingFee = BigDecimal.ZERO;
    private BigDecimal currentShippingDiscount = BigDecimal.ZERO;
    private BigDecimal currentOriginalShippingFee = BigDecimal.ZERO;

    private final ActivityResultLauncher<Intent> mapPickerLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Intent data = result.getData();
                    boolean manualFallback = data.getBooleanExtra(IntentKeys.EXTRA_MANUAL_FALLBACK, false);
                    binding.chkManualFallback.setChecked(manualFallback);
                    if (!manualFallback) {
                        selectedLat = data.getDoubleExtra(IntentKeys.EXTRA_SELECTED_LAT, 10.7769);
                        selectedLng = data.getDoubleExtra(IntentKeys.EXTRA_SELECTED_LNG, 106.7009);
                        String provCode = data.getStringExtra(IntentKeys.EXTRA_SELECTED_PROVINCE_CODE);
                        String provName = data.getStringExtra(IntentKeys.EXTRA_SELECTED_PROVINCE);
                        String wardCode = data.getStringExtra(IntentKeys.EXTRA_SELECTED_WARD_CODE);
                        String wardName = data.getStringExtra(IntentKeys.EXTRA_SELECTED_WARD);
                        if (provName != null && !provName.isBlank()
                                && String.valueOf(binding.edtProvince.getText()).trim().isEmpty()) {
                            selectedProvinceCode = provCode != null ? provCode : "";
                            binding.edtProvince.setText(provName);
                        }
                        if (wardName != null && !wardName.isBlank()
                                && String.valueOf(binding.edtWard.getText()).trim().isEmpty()) {
                            selectedWardCode = wardCode != null ? wardCode : "";
                            binding.edtWard.setText(wardName);
                        }
                    }
                    triggerShippingQuote();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityCheckoutBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        viewModel = new ViewModelProvider(this).get(CheckoutViewModel.class);

        SessionManager session = SessionManager.getInstance(this);
        binding.edtRecipientName.setText(session.getFullName());
        binding.edtRecipientEmail.setText(session.getEmail());

        binding.btnManageSavedAddresses.setOnClickListener(v -> showSavedAddressesDialog());
        binding.btnPickProvince.setOnClickListener(v -> showProvinceSearchDialog());
        binding.btnPickWard.setOnClickListener(v -> showWardSearchDialog());

        binding.btnPickMap.setOnClickListener(v -> launchMapSelection(selectedLat, selectedLng));

        binding.chkManualFallback.setOnCheckedChangeListener((btn, isChecked) -> {
            if (checkoutItems != null) {
                triggerShippingQuote();
            }
        });

        binding.btnCalculateShipping.setOnClickListener(v -> triggerShippingQuote());

        binding.radioPaymentMethod.setOnCheckedChangeListener((group, checkedId) -> updatePaymentModeHint());

        binding.btnPlaceOrder.setOnClickListener(v -> {
            binding.txtCheckoutError.setVisibility(View.GONE);
            String paymentMethod = resolvePaymentMethod();
            BigDecimal expectedTotal = currentSubtotal.add(currentShippingFee);
            viewModel.placeOrder(
                    str(binding.edtRecipientName.getText()),
                    str(binding.edtRecipientPhone.getText()),
                    str(binding.edtRecipientEmail.getText()),
                    selectedProvinceCode,
                    str(binding.edtProvince.getText()),
                    str(binding.edtDistrict.getText()),
                    selectedWardCode,
                    str(binding.edtWard.getText()),
                    str(binding.edtStreetAddress.getText()),
                    str(binding.edtDeliveryNote.getText()),
                    selectedLat,
                    selectedLng,
                    binding.chkManualFallback.isChecked(),
                    binding.chkSaveAddress.isChecked(),
                    paymentMethod,
                    expectedTotal,
                    checkoutItems
            );
        });

        observeViewModel();
        viewModel.loadInitialData();
        updatePaymentModeHint();
    }

    private void observeViewModel() {
        viewModel.getCartState().observe(this, state -> {
            if (state != null && state.status == UiState.Status.SUCCESS && state.data != null) {
                checkoutItems = state.data.items;
                currentSubtotal = state.data.subtotal != null ? state.data.subtotal : BigDecimal.ZERO;
                updateSummary();
                if (!str(binding.edtProvince.getText()).isEmpty()) {
                    triggerShippingQuote();
                }
            }
        });

        viewModel.getSavedAddressesState().observe(this, list -> {
            savedAddresses = list != null ? list : new ArrayList<>();
            if (!appliedDefaultSavedAddress && !savedAddresses.isEmpty()) {
                appliedDefaultSavedAddress = true;
                AddressDto chosen = savedAddresses.get(0);
                for (AddressDto a : savedAddresses) {
                    if (a.isDefault) {
                        chosen = a;
                        break;
                    }
                }
                applyAddressToForm(chosen);
            } else if (savedAddresses.isEmpty()) {
                binding.txtSavedAddressSelected.setText("Sổ địa chỉ: chưa có địa chỉ đã lưu. Bạn có thể thêm mới bên dưới.");
            }
        });

        viewModel.getAddressActionMessage().observe(this, msg -> {
            if (msg != null && !msg.isBlank()) {
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
            }
        });

        viewModel.getPaymentConfigState().observe(this, cfg -> {
            if (cfg == null) return;
            binding.rbGpay.setEnabled(cfg.googlePayAvailable);
            binding.rbVisa.setEnabled(cfg.visaAvailable);
            binding.rbBankQr.setEnabled(cfg.bankQrAvailable);
            binding.rbCod.setEnabled(cfg.codAvailable);
            if (!cfg.googlePayAvailable) binding.rbGpay.setText("Google Pay (Không khả dụng)");
            if (!cfg.bankQrAvailable) binding.rbBankQr.setText("Chuyển khoản QR Ngân hàng (Chưa cấu hình)");
            else if (cfg.bankName != null) {
                binding.rbBankQr.setText("Chuyển khoản QR Ngân hàng (VietQR - " + cfg.bankName + ")");
            }
            updatePaymentModeHint();
        });

        viewModel.getQuoteState().observe(this, state -> {
            if (state == null) return;
            if (state.status == UiState.Status.LOADING) {
                binding.txtShippingQuote.setText("Đang tính phí vận chuyển theo tọa độ Việt Nam...");
            } else if (state.status == UiState.Status.SUCCESS && state.data != null) {
                ShippingQuoteDto q = state.data;
                currentShippingFee = q.shippingFee != null ? q.shippingFee : BigDecimal.ZERO;
                currentShippingDiscount = q.shippingDiscount != null ? q.shippingDiscount : BigDecimal.ZERO;
                currentOriginalShippingFee = q.originalShippingFee != null ? q.originalShippingFee : currentShippingFee;

                StringBuilder sb = new StringBuilder();
                if (q.distanceEstimated && q.distanceKm != null) {
                    sb.append("Ước tính đường chim bay (Haversine): ").append(q.distanceKm).append(" km");
                    if (q.warehouseName != null) sb.append(" từ ").append(q.warehouseName);
                    sb.append("\n(Lưu ý: đây là khoảng cách đường chim bay ước tính, không phải quãng đường đường bộ thực tế)");
                } else {
                    sb.append("Chế độ tính phí: ").append(q.calculationMode);
                }
                sb.append("\nPhí gốc: ").append(CurrencyUtils.formatVnd(currentOriginalShippingFee));
                if (currentShippingDiscount.compareTo(BigDecimal.ZERO) > 0) {
                    sb.append(" | Giảm ship: -").append(CurrencyUtils.formatVnd(currentShippingDiscount));
                }
                sb.append("\nPhí vận chuyển cuối: ").append(CurrencyUtils.formatVnd(currentShippingFee));
                if (!binding.chkManualFallback.isChecked() && selectedLat != null && selectedLng != null) {
                    sb.append(String.format(Locale.US, "\nGhim bản đồ: %.5f, %.5f", selectedLat, selectedLng));
                }
                binding.txtShippingQuote.setText(sb.toString());
                updateSummary();
            } else if (state.status == UiState.Status.ERROR && state.message != null) {
                binding.txtShippingQuote.setText("Lỗi tính phí ship: " + state.message);
            }
        });

        viewModel.getOrderState().observe(this, state -> {
            if (state == null) return;
            binding.progressCheckout.setVisibility(state.status == UiState.Status.LOADING ? View.VISIBLE : View.GONE);
            binding.btnPlaceOrder.setEnabled(state.status != UiState.Status.LOADING);

            if (state.status == UiState.Status.SUCCESS && state.data != null) {
                OrderDto created = state.data;
                Intent ok = new Intent(this, OrderSuccessActivity.class);
                ok.putExtra(IntentKeys.EXTRA_ORDER_ID, created.id);
                ok.putExtra("extra_order_code", created.orderCode);
                ok.putExtra("extra_order_total", created.totalAmount != null ? created.totalAmount.toPlainString() : "0");
                ok.putExtra("extra_order_method", created.intendedPaymentMethod);
                startActivity(ok);
                finish();
            } else if (state.status == UiState.Status.ERROR && state.message != null) {
                binding.txtCheckoutError.setText(state.message);
                binding.txtCheckoutError.setVisibility(View.VISIBLE);
            }
        });
    }

    private void launchMapSelection(Double lat, Double lng) {
        Intent intent = new Intent(this, MapSelectionActivity.class);
        if (lat != null && lng != null) {
            intent.putExtra(IntentKeys.EXTRA_INITIAL_LAT, lat);
            intent.putExtra(IntentKeys.EXTRA_INITIAL_LNG, lng);
        }
        intent.putExtra(IntentKeys.EXTRA_SELECTED_PROVINCE_CODE, selectedProvinceCode);
        intent.putExtra(IntentKeys.EXTRA_SELECTED_PROVINCE, str(binding.edtProvince.getText()));
        mapPickerLauncher.launch(intent);
    }

    private void triggerShippingQuote() {
        String province = str(binding.edtProvince.getText());
        if (province.isEmpty()) {
            binding.txtShippingQuote.setText("Vui lòng chọn Tỉnh/Thành phố để tính phí vận chuyển.");
            return;
        }
        boolean manual = binding.chkManualFallback.isChecked();
        viewModel.calculateShipping(
                selectedProvinceCode,
                province,
                manual ? null : selectedLat,
                manual ? null : selectedLng,
                currentSubtotal,
                manual
        );
    }

    private void applyAddressToForm(AddressDto a) {
        if (a == null) return;
        binding.edtRecipientName.setText(nonNull(a.recipientName));
        binding.edtRecipientPhone.setText(nonNull(a.recipientPhone));
        if (a.recipientEmail != null && !a.recipientEmail.isBlank()) {
            binding.edtRecipientEmail.setText(a.recipientEmail);
        }
        selectedProvinceCode = nonNull(a.provinceCode);
        binding.edtProvince.setText(nonNull(a.province));
        binding.edtDistrict.setText(nonNull(a.district));
        selectedWardCode = nonNull(a.wardCode);
        binding.edtWard.setText(nonNull(a.ward));
        binding.edtStreetAddress.setText(nonNull(a.streetAddress));
        binding.edtDeliveryNote.setText(nonNull(a.deliveryNote));
        if (a.latitude != null && a.longitude != null) {
            selectedLat = a.latitude.doubleValue();
            selectedLng = a.longitude.doubleValue();
            binding.chkManualFallback.setChecked(false);
        }
        binding.chkSaveAddress.setChecked(false);
        binding.txtSavedAddressSelected.setText("Đang dùng địa chỉ"
                + (a.isDefault ? " [Mặc định]: " : ": ")
                + a.recipientName + " — " + a.formatFullAddress());
        triggerShippingQuote();
    }

    private void showSavedAddressesDialog() {
        List<String> items = new ArrayList<>();
        items.add("+ Thêm địa chỉ giao hàng mới");
        for (AddressDto a : savedAddresses) {
            items.add((a.isDefault ? "[Mặc định] " : "") + a.recipientName + " (" + a.recipientPhone + ")\n"
                    + a.formatFullAddress());
        }
        new AlertDialog.Builder(this)
                .setTitle("Sổ địa chỉ giao hàng")
                .setItems(items.toArray(new String[0]), (d, which) -> {
                    if (which == 0) {
                        showAddOrEditAddressDialog(null);
                    } else {
                        AddressDto chosen = savedAddresses.get(which - 1);
                        showAddressActionDialog(chosen);
                    }
                })
                .setNegativeButton("Đóng", null)
                .show();
    }

    private void showAddressActionDialog(AddressDto address) {
        String[] actions = new String[]{
                "Chọn dùng cho đơn hàng này",
                "Xem vị trí ghim trên bản đồ",
                "Chỉnh sửa địa chỉ",
                "Đặt làm địa chỉ mặc định",
                "Xóa địa chỉ này"
        };
        new AlertDialog.Builder(this)
                .setTitle(address.recipientName)
                .setItems(actions, (d, which) -> {
                    if (which == 0) {
                        applyAddressToForm(address);
                    } else if (which == 1) {
                        Double lat = address.latitude != null ? address.latitude.doubleValue() : 10.7769;
                        Double lng = address.longitude != null ? address.longitude.doubleValue() : 106.7009;
                        launchMapSelection(lat, lng);
                    } else if (which == 2) {
                        showAddOrEditAddressDialog(address);
                    } else if (which == 3) {
                        viewModel.setDefaultAddress(address.id);
                    } else if (which == 4) {
                        new AlertDialog.Builder(this)
                                .setTitle("Xác nhận xóa")
                                .setMessage("Bạn muốn xóa địa chỉ giao hàng của " + address.recipientName + "?")
                                .setPositiveButton("Xóa", (d2, w2) -> viewModel.deleteAddress(address.id))
                                .setNegativeButton("Hủy", null)
                                .show();
                    }
                })
                .show();
    }

    private void showAddOrEditAddressDialog(AddressDto existing) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(40, 20, 40, 10);

        EditText edtName = new EditText(this);
        edtName.setHint("Họ tên người nhận");
        EditText edtPhone = new EditText(this);
        edtPhone.setHint("Số điện thoại");
        EditText edtProv = new EditText(this);
        edtProv.setHint("Tỉnh / Thành phố");
        EditText edtWard = new EditText(this);
        edtWard.setHint("Phường / Xã");
        EditText edtStreet = new EditText(this);
        edtStreet.setHint("Số nhà, tên đường");

        if (existing != null) {
            edtName.setText(nonNull(existing.recipientName));
            edtPhone.setText(nonNull(existing.recipientPhone));
            edtProv.setText(nonNull(existing.province));
            edtWard.setText(nonNull(existing.ward));
            edtStreet.setText(nonNull(existing.streetAddress));
        }

        form.addView(edtName);
        form.addView(edtPhone);
        form.addView(edtProv);
        form.addView(edtWard);
        form.addView(edtStreet);

        new AlertDialog.Builder(this)
                .setTitle(existing == null ? "Thêm địa chỉ mới" : "Chỉnh sửa địa chỉ")
                .setView(form)
                .setPositiveButton("Lưu", (d, w) -> {
                    String provName = str(edtProv.getText());
                    VietnamAddressCatalog.ProvinceItem matchedProv =
                            VietnamAddressCatalog.findProvinceByNameOrCode(provName);
                    Map<String, Object> body = new HashMap<>();
                    body.put("recipientName", str(edtName.getText()));
                    body.put("recipientPhone", str(edtPhone.getText()));
                    body.put("country", "Vietnam");
                    if (matchedProv != null) {
                        body.put("provinceCode", matchedProv.code);
                        body.put("province", matchedProv.name);
                        body.put("latitude", existing != null && existing.latitude != null
                                ? existing.latitude.doubleValue() : matchedProv.centerLat);
                        body.put("longitude", existing != null && existing.longitude != null
                                ? existing.longitude.doubleValue() : matchedProv.centerLng);
                    } else {
                        body.put("province", provName);
                    }
                    body.put("district", existing != null ? nonNull(existing.district) : "");
                    body.put("ward", str(edtWard.getText()));
                    body.put("streetAddress", str(edtStreet.getText()));
                    body.put("isDefault", existing == null || existing.isDefault);
                    viewModel.saveAddressToProfile(existing != null ? existing.id : null, body);
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void showProvinceSearchDialog() {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(32, 16, 32, 16);

        EditText edtSearch = new EditText(this);
        edtSearch.setHint("Tìm tỉnh/thành (có dấu hoặc không dấu, vd: hcm, ha noi)...");
        ListView listView = new ListView(this);
        container.addView(edtSearch);
        container.addView(listView);

        List<VietnamAddressCatalog.ProvinceItem> currentResults =
                new ArrayList<>(VietnamAddressCatalog.searchProvinces(""));
        List<String> labels = new ArrayList<>();
        for (VietnamAddressCatalog.ProvinceItem p : currentResults) {
            labels.add(p.name + " [" + p.code + "]");
        }
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, labels);
        listView.setAdapter(adapter);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Chọn Tỉnh / Thành phố Việt Nam (2 cấp)")
                .setView(container)
                .setNegativeButton("Đóng", null)
                .create();

        edtSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                currentResults.clear();
                currentResults.addAll(VietnamAddressCatalog.searchProvinces(s != null ? s.toString() : ""));
                labels.clear();
                for (VietnamAddressCatalog.ProvinceItem p : currentResults) {
                    labels.add(p.name + " [" + p.code + "]");
                }
                adapter.notifyDataSetChanged();
            }
        });

        listView.setOnItemClickListener((parent, view, pos, id) -> {
            VietnamAddressCatalog.ProvinceItem chosen = currentResults.get(pos);
            selectedProvinceCode = chosen.code;
            binding.edtProvince.setText(chosen.name);
            selectedWardCode = "";
            binding.edtWard.setText("");
            if (!binding.chkManualFallback.isChecked()) {
                selectedLat = chosen.centerLat;
                selectedLng = chosen.centerLng;
            }
            dialog.dismiss();
            triggerShippingQuote();
        });

        dialog.show();
    }

    private void showWardSearchDialog() {
        String provName = str(binding.edtProvince.getText());
        if (selectedProvinceCode.isEmpty() && !provName.isEmpty()) {
            VietnamAddressCatalog.ProvinceItem matched = VietnamAddressCatalog.findProvinceByNameOrCode(provName);
            if (matched != null) selectedProvinceCode = matched.code;
        }
        if (selectedProvinceCode.isEmpty()) {
            Toast.makeText(this, "Vui lòng chọn Tỉnh/Thành phố trước.", Toast.LENGTH_SHORT).show();
            return;
        }

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(32, 16, 32, 16);

        EditText edtSearch = new EditText(this);
        edtSearch.setHint("Tìm Phường / Xã (hỗ trợ không dấu)...");
        ListView listView = new ListView(this);
        container.addView(edtSearch);
        container.addView(listView);

        List<VietnamAddressCatalog.WardItem> currentResults =
                new ArrayList<>(VietnamAddressCatalog.searchWards(selectedProvinceCode, ""));
        List<String> labels = new ArrayList<>();
        for (VietnamAddressCatalog.WardItem w : currentResults) {
            labels.add(w.name + " [" + w.code + "]");
        }
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, labels);
        listView.setAdapter(adapter);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Chọn Phường / Xã")
                .setView(container)
                .setNegativeButton("Đóng", null)
                .create();

        edtSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                currentResults.clear();
                currentResults.addAll(VietnamAddressCatalog.searchWards(
                        selectedProvinceCode, s != null ? s.toString() : ""));
                labels.clear();
                for (VietnamAddressCatalog.WardItem w : currentResults) {
                    labels.add(w.name + " [" + w.code + "]");
                }
                adapter.notifyDataSetChanged();
            }
        });

        listView.setOnItemClickListener((parent, view, pos, id) -> {
            VietnamAddressCatalog.WardItem chosen = currentResults.get(pos);
            selectedWardCode = chosen.code;
            binding.edtWard.setText(chosen.name);
            if (!binding.chkManualFallback.isChecked()) {
                selectedLat = chosen.centerLat;
                selectedLng = chosen.centerLng;
            }
            dialog.dismiss();
            triggerShippingQuote();
        });

        dialog.show();
    }

    private String resolvePaymentMethod() {
        int id = binding.radioPaymentMethod.getCheckedRadioButtonId();
        if (id == binding.rbBankQr.getId()) return "BANK_TRANSFER_QR";
        if (id == binding.rbGpay.getId()) return "GOOGLE_PAY_TEST";
        if (id == binding.rbVisa.getId()) return "VISA_SANDBOX";
        return "COD";
    }

    private void updatePaymentModeHint() {
        String method = resolvePaymentMethod();
        PaymentDto.PaymentConfigDto cfg = viewModel.getPaymentConfigState().getValue();
        switch (method) {
            case "BANK_TRANSFER_QR" -> binding.txtPaymentModeInfo.setText(
                    "Chế độ: " + (cfg != null && cfg.bankQrMode != null ? cfg.bankQrMode : "MANUAL_VERIFICATION / WEBHOOK")
                            + " — Mã VietQR chuẩn EMVCo tạo sau khi Seller duyệt đơn. Mở QR chỉ giữ trạng thái PENDING cho tới khi đối soát.");
            case "GOOGLE_PAY_TEST" -> binding.txtPaymentModeInfo.setText(
                    "Chế độ: " + (cfg != null && cfg.googlePayMode != null ? cfg.googlePayMode : "SANDBOX TEST")
                            + " — Môi trường thử nghiệm Google Pay, không trừ tiền thật.");
            case "VISA_SANDBOX" -> binding.txtPaymentModeInfo.setText(
                    "Chế độ: SANDBOX — Hệ thống không bao giờ lưu số thẻ hay CVV.");
            default -> binding.txtPaymentModeInfo.setText(
                    "COD — Thanh toán trực tiếp bằng tiền mặt khi nhận hàng.");
        }
    }

    private void updateSummary() {
        BigDecimal total = currentSubtotal.add(currentShippingFee);
        StringBuilder sb = new StringBuilder();
        sb.append("Tạm tính sản phẩm: ").append(CurrencyUtils.formatVnd(currentSubtotal))
                .append("\nPhí vận chuyển gốc: ").append(CurrencyUtils.formatVnd(currentOriginalShippingFee));
        if (currentShippingDiscount.compareTo(BigDecimal.ZERO) > 0) {
            sb.append("\nGiảm phí vận chuyển: -").append(CurrencyUtils.formatVnd(currentShippingDiscount));
        }
        sb.append("\nPhí vận chuyển cuối: ").append(CurrencyUtils.formatVnd(currentShippingFee))
                .append("\nTổng thanh toán: ").append(CurrencyUtils.formatVnd(total));
        binding.txtCheckoutSummary.setText(sb.toString());
    }

    private static String str(CharSequence cs) {
        return cs != null ? cs.toString().trim() : "";
    }

    private static String nonNull(String s) {
        return s != null ? s : "";
    }
}
