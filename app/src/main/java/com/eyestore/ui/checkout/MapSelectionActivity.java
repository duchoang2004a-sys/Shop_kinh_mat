package com.eyestore.ui.checkout;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.eyestore.R;
import com.eyestore.core.constants.IntentKeys;
import com.eyestore.core.utils.ValidationUtils;
import com.eyestore.databinding.ActivityMapSelectionBinding;
import com.eyestore.domain.rules.VietnamAddressCatalog;

import java.util.List;
import java.util.Locale;

public class MapSelectionActivity extends AppCompatActivity {
    private ActivityMapSelectionBinding binding;
    private final MapProvider mapProvider = new DefaultMapProvider();
    private boolean updatingText = false;

    private String selectedProvinceCode = "";
    private String selectedProvinceName = "";
    private String selectedWardCode = "";
    private String selectedWardName = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMapSelectionBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        double[] warehouse = mapProvider.getDefaultWarehouseCoordinates();
        binding.vietnamMapView.setWarehouseCoordinates(warehouse[0], warehouse[1]);
        binding.txtMapProviderNote.setText(mapProvider.getProviderName()
                + "\nKho xuất phát: " + mapProvider.getWarehouseName()
                + String.format(Locale.US, " (%.4f, %.4f)", warehouse[0], warehouse[1]));

        double initLat = getIntent().getDoubleExtra(IntentKeys.EXTRA_INITIAL_LAT, Double.NaN);
        double initLng = getIntent().getDoubleExtra(IntentKeys.EXTRA_INITIAL_LNG, Double.NaN);
        selectedProvinceCode = nonNull(getIntent().getStringExtra(IntentKeys.EXTRA_SELECTED_PROVINCE_CODE));
        selectedProvinceName = nonNull(getIntent().getStringExtra(IntentKeys.EXTRA_SELECTED_PROVINCE));
        selectedWardCode = nonNull(getIntent().getStringExtra(IntentKeys.EXTRA_SELECTED_WARD_CODE));
        selectedWardName = nonNull(getIntent().getStringExtra(IntentKeys.EXTRA_SELECTED_WARD));

        if (Double.isNaN(initLat) || Double.isNaN(initLng)) {
            VietnamAddressCatalog.ProvinceItem matched = VietnamAddressCatalog.findProvinceByNameOrCode(
                    !selectedProvinceCode.isEmpty() ? selectedProvinceCode : selectedProvinceName);
            if (matched != null) {
                initLat = matched.centerLat;
                initLng = matched.centerLng;
            } else {
                initLat = 10.7769;
                initLng = 106.7009;
            }
        }

        binding.vietnamMapView.setOnPinChangedListener(this::onPinUpdated);
        binding.vietnamMapView.setPinCoordinates(initLat, initLng, true, true);

        binding.btnZoomIn.setOnClickListener(v -> binding.vietnamMapView.zoomIn());
        binding.btnZoomOut.setOnClickListener(v -> binding.vietnamMapView.zoomOut());
        binding.btnMapReset.setOnClickListener(v -> binding.vietnamMapView.resetToVietnam());

        binding.btnJumpCity.setOnClickListener(v -> showQuickProvinceJumpDialog());

        binding.btnApplyCoords.setOnClickListener(v -> {
            try {
                double lat = Double.parseDouble(String.valueOf(binding.edtLat.getText()).trim());
                double lng = Double.parseDouble(String.valueOf(binding.edtLng.getText()).trim());
                if (!ValidationUtils.isValidCoordinates(lat, lng)) {
                    Toast.makeText(this, "Tọa độ địa lý không hợp lệ.", Toast.LENGTH_SHORT).show();
                    return;
                }
                binding.vietnamMapView.setPinCoordinates(lat, lng, true, true);
            } catch (NumberFormatException ex) {
                Toast.makeText(this, "Vui lòng nhập số Lat/Lng hợp lệ.", Toast.LENGTH_SHORT).show();
            }
        });

        binding.btnConfirmLocation.setOnClickListener(v -> {
            try {
                double lat = Double.parseDouble(String.valueOf(binding.edtLat.getText()).trim());
                double lng = Double.parseDouble(String.valueOf(binding.edtLng.getText()).trim());
                if (!ValidationUtils.isValidCoordinates(lat, lng)) {
                    Toast.makeText(this, "Tọa độ không hợp lệ.", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (!mapProvider.isWithinServiceArea(lat, lng)) {
                    Toast.makeText(this,
                            "Vị trí nằm ngoài phạm vi giao hàng tại Việt Nam. Hãy chọn điểm trong lãnh thổ Việt Nam hoặc chuyển sang nhập thủ công.",
                            Toast.LENGTH_LONG).show();
                    return;
                }
                Intent data = new Intent();
                data.putExtra(IntentKeys.EXTRA_SELECTED_LAT, lat);
                data.putExtra(IntentKeys.EXTRA_SELECTED_LNG, lng);
                data.putExtra(IntentKeys.EXTRA_MANUAL_FALLBACK, false);
                if (!selectedProvinceCode.isEmpty()) {
                    data.putExtra(IntentKeys.EXTRA_SELECTED_PROVINCE_CODE, selectedProvinceCode);
                }
                if (!selectedProvinceName.isEmpty()) {
                    data.putExtra(IntentKeys.EXTRA_SELECTED_PROVINCE, selectedProvinceName);
                }
                if (!selectedWardCode.isEmpty()) {
                    data.putExtra(IntentKeys.EXTRA_SELECTED_WARD_CODE, selectedWardCode);
                }
                if (!selectedWardName.isEmpty()) {
                    data.putExtra(IntentKeys.EXTRA_SELECTED_WARD, selectedWardName);
                }
                setResult(RESULT_OK, data);
                finish();
            } catch (NumberFormatException e) {
                Toast.makeText(this, "Vui lòng nhập số tọa độ hợp lệ.", Toast.LENGTH_SHORT).show();
            }
        });

        binding.btnManualFallbackMode.setOnClickListener(v -> {
            Intent data = new Intent();
            data.putExtra(IntentKeys.EXTRA_MANUAL_FALLBACK, true);
            setResult(RESULT_OK, data);
            finish();
        });
    }

    private void onPinUpdated(double lat, double lng, boolean withinVietnam, double distanceKm) {
        if (!updatingText) {
            updatingText = true;
            binding.edtLat.setText(String.format(Locale.US, "%.6f", lat));
            binding.edtLng.setText(String.format(Locale.US, "%.6f", lng));
            updatingText = false;
        }

        if (withinVietnam) {
            VietnamAddressCatalog.WardItem nearestWard = VietnamAddressCatalog.findNearestWard(lat, lng);
            VietnamAddressCatalog.ProvinceItem nearestProv = VietnamAddressCatalog.findNearestProvince(lat, lng);
            if (nearestProv != null) {
                selectedProvinceCode = nearestProv.code;
                selectedProvinceName = nearestProv.name;
            }
            if (nearestWard != null && nearestProv != null && nearestWard.provinceCode.equals(nearestProv.code)) {
                selectedWardCode = nearestWard.code;
                selectedWardName = nearestWard.name;
            } else {
                selectedWardCode = "";
                selectedWardName = "";
            }
            binding.txtMapStatus.setTextColor(getColor(R.color.eyestore_sage));
            binding.txtMapStatus.setText(String.format(Locale.US,
                    "Hợp lệ trong phạm vi giao hàng Việt Nam\nTọa độ ghim: %.5f, %.5f\nGợi ý khu vực: %s%s\nƯớc tính đường chim bay (Haversine): %.2f km từ kho (không phải lộ trình đường bộ)",
                    lat, lng,
                    !selectedWardName.isEmpty() ? selectedWardName + ", " : "",
                    selectedProvinceName,
                    distanceKm));
        } else {
            binding.txtMapStatus.setTextColor(getColor(R.color.eyestore_danger));
            binding.txtMapStatus.setText(String.format(Locale.US,
                    "CẢNH BÁO: Tọa độ (%.5f, %.5f) nằm NGOÀI phạm vi giao hàng tại Việt Nam!\nVui lòng kéo ghim vào lãnh thổ Việt Nam hoặc chọn \"Nhập địa chỉ thủ công\".",
                    lat, lng));
        }
    }

    private void showQuickProvinceJumpDialog() {
        List<VietnamAddressCatalog.ProvinceItem> provinces = VietnamAddressCatalog.getActiveProvinces();
        String[] labels = new String[provinces.size()];
        for (int i = 0; i < provinces.size(); i++) {
            labels[i] = provinces.get(i).name + " (" + provinces.get(i).regionZone + ")";
        }
        new AlertDialog.Builder(this)
                .setTitle("Chuyển nhanh tới Tỉnh / Thành phố")
                .setItems(labels, (d, which) -> {
                    VietnamAddressCatalog.ProvinceItem p = provinces.get(which);
                    selectedProvinceCode = p.code;
                    selectedProvinceName = p.name;
                    binding.vietnamMapView.setPinCoordinates(p.centerLat, p.centerLng, true, true);
                })
                .setNegativeButton("Đóng", null)
                .show();
    }

    private static String nonNull(String s) {
        return s != null ? s : "";
    }
}
