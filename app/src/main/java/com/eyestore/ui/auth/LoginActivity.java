package com.eyestore.ui.auth;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import com.eyestore.core.constants.IntentKeys;
import com.eyestore.core.constants.RoleConstants;
import com.eyestore.core.network.SessionManager;
import com.eyestore.core.utils.PendingPurchaseIntent;
import com.eyestore.core.utils.ValidationUtils;
import com.eyestore.databinding.ActivityLoginBinding;
import com.eyestore.navigation.RoleNavigator;
import com.eyestore.ui.common.UiState;
import com.eyestore.ui.product.ProductDetailActivity;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class LoginActivity extends AppCompatActivity {
    private static final Pattern HOTLINE_PATTERN = Pattern.compile("([0-9+][0-9\\s\\-]{7,15})");

    private ActivityLoginBinding binding;
    private AuthViewModel viewModel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        viewModel = new ViewModelProvider(this).get(AuthViewModel.class);

        binding.btnLogin.setOnClickListener(v -> {
            String identifier = String.valueOf(binding.edtEmail.getText()).trim();
            String password = String.valueOf(binding.edtPassword.getText());
            if (!ValidationUtils.isValidEmail(identifier) && !ValidationUtils.isValidPhone(identifier)) {
                showError("Vui lòng nhập email hoặc số điện thoại hợp lệ.");
                return;
            }
            if (password.isBlank()) {
                showError("Vui lòng nhập mật khẩu.");
                return;
            }
            binding.txtLoginError.setVisibility(View.GONE);
            viewModel.login(identifier, password);
        });

        binding.txtForgotPassword.setOnClickListener(v ->
                startActivity(new Intent(this, ForgotPasswordActivity.class)));

        binding.btnGoRegister.setOnClickListener(v ->
                startActivity(new Intent(this, RegisterActivity.class)));

        binding.txtContinueGuest.setOnClickListener(v -> {
            RoleNavigator.navigateHome(this);
            finish();
        });

        viewModel.getAuthState().observe(this, state -> {
            if (state == null) return;
            binding.progressLogin.setVisibility(state.status == UiState.Status.LOADING ? View.VISIBLE : View.GONE);
            binding.btnLogin.setEnabled(state.status != UiState.Status.LOADING);

            if (state.status == UiState.Status.SUCCESS) {
                handlePostLoginNavigation();
            } else if (state.status == UiState.Status.ERROR
                    || state.status == UiState.Status.OFFLINE
                    || state.status == UiState.Status.PERMISSION_DENIED
                    || state.status == UiState.Status.VALIDATION_ERROR) {
                showError(state.message);
                if ("ACCOUNT_LOCKED".equals(state.errorCode)) {
                    showAccountLockedDialog(state.message);
                }
            }
        });
    }

    private void showAccountLockedDialog(String message) {
        String displayMsg = (message != null && !message.isBlank())
                ? message
                : "Tài khoản đã bị khóa. Vui lòng liên hệ Admin hoặc gọi số hotline: 0901000001";
        String hotline = extractHotline(displayMsg);

        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle("Tài khoản đã bị khóa")
                .setMessage(displayMsg)
                .setNegativeButton("Đóng", null);

        if (hotline != null && !hotline.isEmpty()) {
            builder.setPositiveButton("Gọi hotline", (dialog, which) -> {
                try {
                    Intent dial = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + hotline));
                    startActivity(dial);
                } catch (Exception ignored) {}
            });
        }
        builder.show();
    }

    private static String extractHotline(String message) {
        if (message == null) return null;
        Matcher m = HOTLINE_PATTERN.matcher(message);
        String last = null;
        while (m.find()) {
            last = m.group(1).replaceAll("\\s+", "");
        }
        return last;
    }

    private void handlePostLoginNavigation() {
        SessionManager session = SessionManager.getInstance(this);
        PendingPurchaseIntent pending = session.consumePendingPurchaseIntent();
        if (pending != null && RoleConstants.CUSTOMER.equals(session.getPrimaryRole())) {
            Intent resume = new Intent(this, ProductDetailActivity.class);
            resume.putExtra(IntentKeys.EXTRA_PRODUCT_ID, pending.getProductId());
            resume.putExtra(IntentKeys.EXTRA_PENDING_ACTION, pending.getAction());
            resume.putExtra(IntentKeys.EXTRA_PENDING_QTY, pending.getQuantity());
            startActivity(resume);
            finish();
            return;
        }
        RoleNavigator.navigateHome(this);
        finish();
    }

    private void showError(String msg) {
        binding.txtLoginError.setText(msg);
        binding.txtLoginError.setVisibility(View.VISIBLE);
    }
}
