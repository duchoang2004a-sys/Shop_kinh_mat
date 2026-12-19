package com.eyestore.ui.auth;

import android.os.Bundle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import com.eyestore.core.utils.ValidationUtils;
import com.eyestore.databinding.ActivityForgotPasswordBinding;
import com.eyestore.ui.common.UiState;

public class ForgotPasswordActivity extends AppCompatActivity {
    private ActivityForgotPasswordBinding binding;
    private AuthViewModel viewModel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityForgotPasswordBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        viewModel = new ViewModelProvider(this).get(AuthViewModel.class);

        binding.btnSendCode.setOnClickListener(v -> {
            String email = String.valueOf(binding.edtEmail.getText()).trim();
            if (!ValidationUtils.isValidEmail(email)) {
                binding.txtStatus.setText("Vui lòng nhập email hợp lệ.");
                return;
            }
            viewModel.forgotPassword(email);
        });

        binding.btnResetPassword.setOnClickListener(v -> {
            String email = String.valueOf(binding.edtEmail.getText()).trim();
            String code = String.valueOf(binding.edtCode.getText()).trim();
            String newPw = String.valueOf(binding.edtNewPassword.getText());
            if (!ValidationUtils.isValidEmail(email) || code.isEmpty() || !ValidationUtils.isStrongPassword(newPw)) {
                binding.txtStatus.setText("Vui lòng nhập đầy đủ email, mã xác nhận và mật khẩu mới mạnh.");
                return;
            }
            viewModel.resetPassword(email, code, newPw);
        });

        viewModel.getResetState().observe(this, state -> {
            if (state == null) return;
            if (state.status == UiState.Status.LOADING) {
                binding.txtStatus.setText("Đang xử lý...");
            } else if (state.status == UiState.Status.SUCCESS) {
                binding.txtStatus.setText(state.data);
            } else if (state.message != null) {
                binding.txtStatus.setText(state.message);
            }
        });
    }
}
