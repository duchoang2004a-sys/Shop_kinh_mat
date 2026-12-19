package com.eyestore.ui.profile;

import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.eyestore.BuildConfig;
import com.eyestore.core.network.SessionManager;
import com.eyestore.core.utils.ValidationUtils;
import com.eyestore.data.model.UserDto;
import com.eyestore.data.repository.AuthRepository;
import com.eyestore.data.repository.RepoCallback;
import com.eyestore.databinding.ActivitySettingsBinding;
import com.eyestore.navigation.RoleNavigator;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class SettingsActivity extends AppCompatActivity {
    private ActivitySettingsBinding binding;
    private AuthRepository authRepository;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivitySettingsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        authRepository = new AuthRepository(this);

        SessionManager session = SessionManager.getInstance(this);
        binding.txtAppInfo.setText("EyeStore Android (Java + XML)\nPhiên bản: "
                + BuildConfig.VERSION_NAME
                + "\nVai trò hiện tại: " + session.getPrimaryRole()
                + "\nGoogle Pay Env: " + BuildConfig.GOOGLE_PAY_ENV);

        boolean loggedIn = session.isLoggedIn();
        binding.sectionAccountTools.setVisibility(loggedIn ? View.VISIBLE : View.GONE);
        binding.btnLogoutSettings.setVisibility(loggedIn ? View.VISIBLE : View.GONE);

        if (loggedIn) {
            binding.edtProfileName.setText(session.getFullName());
            loadProfileAndAddresses();
        }

        binding.btnSaveProfile.setOnClickListener(v -> {
            String fullName = String.valueOf(binding.edtProfileName.getText()).trim();
            String phone = String.valueOf(binding.edtProfilePhone.getText()).trim();
            if (fullName.isEmpty() || !ValidationUtils.isValidPhone(phone)) {
                showStatus("Họ tên không trống và SĐT từ 9-15 chữ số.");
                return;
            }
            authRepository.updateProfile(fullName, phone, new RepoCallback<>() {
                @Override
                public void onSuccess(UserDto data) {
                    runOnUiThread(() -> showStatus("Đã cập nhật hồ sơ thành công."));
                }

                @Override
                public void onError(String errorCode, String message, boolean offline) {
                    runOnUiThread(() -> showStatus(message));
                }
            });
        });

        binding.btnChangePassword.setOnClickListener(v -> {
            String currentPw = String.valueOf(binding.edtCurrentPassword.getText());
            String newPw = String.valueOf(binding.edtNewPassword.getText());
            if (currentPw.isEmpty() || !ValidationUtils.isStrongPassword(newPw)) {
                showStatus("Nhập mật khẩu hiện tại và mật khẩu mới >= 8 ký tự (chữ + số).");
                return;
            }
            authRepository.changePassword(currentPw, newPw, new RepoCallback<>() {
                @Override
                public void onSuccess(Boolean data) {
                    runOnUiThread(() -> {
                        binding.edtCurrentPassword.setText("");
                        binding.edtNewPassword.setText("");
                        showStatus("Đổi mật khẩu thành công.");
                    });
                }

                @Override
                public void onError(String errorCode, String message, boolean offline) {
                    runOnUiThread(() -> showStatus(message));
                }
            });
        });

        binding.btnAddAddress.setOnClickListener(v -> showAddAddressDialog());

        binding.btnLogoutSettings.setOnClickListener(v -> {
            authRepository.logout();
            RoleNavigator.navigateHome(this);
            finish();
        });
    }

    private void loadProfileAndAddresses() {
        authRepository.getProfile(new RepoCallback<>() {
            @Override
            public void onSuccess(Map<String, Object> data) {
                runOnUiThread(() -> {
                    if (data == null) return;
                    Object userObj = data.get("user");
                    if (userObj instanceof Map<?, ?> u) {
                        Object fn = u.get("fullName");
                        Object ph = u.get("phone");
                        if (fn != null) binding.edtProfileName.setText(String.valueOf(fn));
                        if (ph != null) binding.edtProfilePhone.setText(String.valueOf(ph));
                    }
                    bindAddressList(data.get("addresses"));
                });
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {
                runOnUiThread(() -> binding.txtSavedAddresses.setText("Không thể tải địa chỉ: " + message));
            }
        });
    }

    private void bindAddressList(Object addressesObj) {
        if (!(addressesObj instanceof List<?> list) || list.isEmpty()) {
            binding.txtSavedAddresses.setText("Chưa có địa chỉ nào được lưu.");
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (Object item : list) {
            if (item instanceof Map<?, ?> a) {
                sb.append("• ").append(a.get("recipientName")).append(" (").append(a.get("recipientPhone")).append(")")
                        .append(Boolean.TRUE.equals(a.get("default")) ? " [Mặc định]" : "")
                        .append("\n  ").append(a.get("streetAddress")).append(", ")
                        .append(a.get("ward")).append(", ").append(a.get("district")).append(", ")
                        .append(a.get("province")).append("\n");
            }
        }
        binding.txtSavedAddresses.setText(sb.toString().trim());
    }

    private void showAddAddressDialog() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(40, 20, 40, 10);

        EditText edtRecip = new EditText(this);
        edtRecip.setHint("Tên người nhận");
        EditText edtPhone = new EditText(this);
        edtPhone.setHint("Số điện thoại");
        EditText edtProv = new EditText(this);
        edtProv.setHint("Tỉnh / Thành phố");
        EditText edtDist = new EditText(this);
        edtDist.setHint("Quận / Huyện");
        EditText edtWard = new EditText(this);
        edtWard.setHint("Phường / Xã");
        EditText edtStreet = new EditText(this);
        edtStreet.setHint("Số nhà, tên đường");

        form.addView(edtRecip);
        form.addView(edtPhone);
        form.addView(edtProv);
        form.addView(edtDist);
        form.addView(edtWard);
        form.addView(edtStreet);

        new AlertDialog.Builder(this)
                .setTitle("Thêm địa chỉ giao hàng")
                .setView(form)
                .setPositiveButton("Lưu", (d, w) -> {
                    Map<String, Object> body = new HashMap<>();
                    body.put("recipientName", edtRecip.getText().toString().trim());
                    body.put("recipientPhone", edtPhone.getText().toString().trim());
                    body.put("province", edtProv.getText().toString().trim());
                    body.put("district", edtDist.getText().toString().trim());
                    body.put("ward", edtWard.getText().toString().trim());
                    body.put("streetAddress", edtStreet.getText().toString().trim());
                    body.put("isDefault", true);

                    authRepository.addAddress(body, new RepoCallback<>() {
                        @Override
                        public void onSuccess(Map<String, Object> data) {
                            runOnUiThread(() -> {
                                bindAddressList(data.get("addresses"));
                                showStatus("Đã thêm địa chỉ giao hàng mới.");
                            });
                        }

                        @Override
                        public void onError(String errorCode, String message, boolean offline) {
                            runOnUiThread(() -> showStatus(message));
                        }
                    });
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void showStatus(String msg) {
        binding.txtSettingsStatus.setText(msg);
        binding.txtSettingsStatus.setVisibility(View.VISIBLE);
    }
}
