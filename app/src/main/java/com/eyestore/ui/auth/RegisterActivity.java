package com.eyestore.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import com.eyestore.core.constants.IntentKeys;
import com.eyestore.core.network.SessionManager;
import com.eyestore.core.utils.PendingPurchaseIntent;
import com.eyestore.core.utils.ValidationUtils;
import com.eyestore.databinding.ActivityRegisterBinding;
import com.eyestore.navigation.RoleNavigator;
import com.eyestore.ui.common.UiState;
import com.eyestore.ui.product.ProductDetailActivity;

public class RegisterActivity extends AppCompatActivity {
    private ActivityRegisterBinding binding;
    private AuthViewModel viewModel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityRegisterBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        viewModel = new ViewModelProvider(this).get(AuthViewModel.class);

        binding.btnRegister.setOnClickListener(v -> {
            String fullName = String.valueOf(binding.edtFullName.getText()).trim();
            String email = String.valueOf(binding.edtEmail.getText()).trim();
            String phone = String.valueOf(binding.edtPhone.getText()).trim();
            String password = String.valueOf(binding.edtPassword.getText());
            String confirmPassword = String.valueOf(binding.edtConfirmPassword.getText());
            boolean agreedToTerms = binding.chkAgreeTerms.isChecked();

            if (fullName.isEmpty()) {
                showError("Vui lòng nhập họ tên.");
                return;
            }
            if (!ValidationUtils.isValidEmail(email)) {
                showError("Email không hợp lệ.");
                return;
            }
            if (!ValidationUtils.isValidPhone(phone)) {
                showError("Số điện thoại phải từ 9-15 chữ số.");
                return;
            }
            if (!ValidationUtils.isStrongPassword(password)) {
                showError("Mật khẩu cần tối thiểu 8 ký tự, gồm chữ và số.");
                return;
            }
            if (!password.equals(confirmPassword)) {
                showError("Mật khẩu xác nhận không khớp.");
                return;
            }
            if (!agreedToTerms) {
                showError("Vui lòng xác nhận đồng ý điều khoản sử dụng.");
                return;
            }
            binding.txtRegisterError.setVisibility(View.GONE);
            viewModel.register(fullName, email, phone, password, confirmPassword, true);
        });

        viewModel.getAuthState().observe(this, state -> {
            if (state == null) return;
            binding.progressRegister.setVisibility(state.status == UiState.Status.LOADING ? View.VISIBLE : View.GONE);
            binding.btnRegister.setEnabled(state.status != UiState.Status.LOADING);

            if (state.status == UiState.Status.SUCCESS) {
                PendingPurchaseIntent pending = SessionManager.getInstance(this).consumePendingPurchaseIntent();
                if (pending != null) {
                    Intent resume = new Intent(this, ProductDetailActivity.class);
                    resume.putExtra(IntentKeys.EXTRA_PRODUCT_ID, pending.getProductId());
                    resume.putExtra(IntentKeys.EXTRA_PENDING_ACTION, pending.getAction());
                    resume.putExtra(IntentKeys.EXTRA_PENDING_QTY, pending.getQuantity());
                    startActivity(resume);
                } else {
                    RoleNavigator.navigateHome(this);
                }
                finish();
            } else if (state.status == UiState.Status.ERROR || state.status == UiState.Status.OFFLINE) {
                showError(state.message);
            }
        });
    }

    private void showError(String msg) {
        binding.txtRegisterError.setText(msg);
        binding.txtRegisterError.setVisibility(View.VISIBLE);
    }
}
