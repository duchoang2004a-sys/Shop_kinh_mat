package com.eyestore.ui.admin;

import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import com.eyestore.core.constants.IntentKeys;
import com.eyestore.core.constants.RoleConstants;
import com.eyestore.core.network.SessionManager;
import com.eyestore.core.utils.CurrencyUtils;
import com.eyestore.data.model.AuditLogDto;
import com.eyestore.data.model.UserDetailDto;
import com.eyestore.databinding.ActivityAdminUserDetailBinding;
import com.eyestore.domain.rules.OrderFlowRules;
import com.eyestore.ui.common.UiState;

import java.util.Locale;

public class AdminUserDetailActivity extends AppCompatActivity {
    private ActivityAdminUserDetailBinding binding;
    private AdminViewModel viewModel;
    private String userId;
    private UserDetailDto currentDetail;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!RoleConstants.SUPER_ADMIN.equals(SessionManager.getInstance(this).getPrimaryRole())) {
            finish();
            return;
        }
        binding = ActivityAdminUserDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        userId = getIntent() != null ? getIntent().getStringExtra(IntentKeys.EXTRA_USER_ID) : null;
        if (userId == null || userId.isBlank()) {
            finish();
            return;
        }

        viewModel = new ViewModelProvider(this).get(AdminViewModel.class);

        binding.btnUserDetailBack.setOnClickListener(v -> finish());
        binding.btnDetailEditInfo.setOnClickListener(v -> showEditDialog());
        binding.btnDetailToggleLock.setOnClickListener(v -> confirmToggleLock());
        binding.btnDetailToggleSeller.setOnClickListener(v -> confirmToggleRole("SELLER"));
        binding.btnDetailToggleAdmin.setOnClickListener(v -> confirmToggleRole("SUPER_ADMIN"));

        viewModel.getUserDetailState().observe(this, state -> {
            if (state == null) return;
            binding.progressUserDetail.setVisibility(
                    state.status == UiState.Status.LOADING ? View.VISIBLE : View.GONE);
            if (state.status == UiState.Status.SUCCESS && state.data != null) {
                renderDetail(state.data);
            } else if (state.status == UiState.Status.ERROR && state.message != null) {
                showStatus(state.message);
            }
        });

        viewModel.getStatusMessage().observe(this, this::showStatus);
        viewModel.loadUserDetail(userId);
    }

    private void renderDetail(UserDetailDto d) {
        currentDetail = d;
        String name = (d.fullName != null && !d.fullName.isBlank()) ? d.fullName : d.email;
        binding.txtDetailAvatar.setText(extractInitials(name));
        binding.txtDetailName.setText(name);
        binding.txtDetailEmail.setText("Email: " + (d.email != null ? d.email : "-"));
        binding.txtDetailPhone.setText("SĐT: " + (d.phone != null && !d.phone.isBlank() ? d.phone : "Chưa cập nhật"));

        boolean locked = "LOCKED".equalsIgnoreCase(d.status);
        String rolesStr = (d.roles != null && !d.roles.isEmpty()) ? String.join(", ", d.roles) : "CUSTOMER";
        binding.txtDetailRolesMeta.setText("Vai trò: " + rolesStr + " • Trạng thái: " + (locked ? "Đang khóa (LOCKED)" : "Hoạt động (ACTIVE)"));
        binding.txtDetailCreated.setText("Ngày tạo: " + (d.createdAt != null ? d.createdAt : "-")
                + " • Xác thực email: " + (d.emailVerified ? "Đã xác thực" : "Chưa"));

        boolean isSeller = d.roles != null && d.roles.contains("SELLER");
        boolean isAdmin = d.roles != null && d.roles.contains("SUPER_ADMIN");
        binding.btnDetailToggleLock.setText(locked ? "Mở khóa TK" : "Khóa tài khoản");
        binding.btnDetailToggleSeller.setText(isSeller ? "- Quyền Seller" : "+ Quyền Seller");
        binding.btnDetailToggleAdmin.setText(isAdmin ? "- Quyền Admin" : "+ Quyền Admin");

        binding.txtDetailOrdersHeader.setText("Đơn hàng gần đây (" + d.orderCount + " đơn)");
        if (d.recentOrders != null && !d.recentOrders.isEmpty()) {
            StringBuilder ob = new StringBuilder();
            for (UserDetailDto.UserOrderBrief o : d.recentOrders) {
                ob.append("• #").append(o.orderCode)
                        .append(" — ").append(CurrencyUtils.formatVnd(o.totalAmount))
                        .append(" [").append(OrderFlowRules.formatOrderStatusLabel(o.orderStatus)).append("]\n");
            }
            binding.txtDetailOrdersBody.setText(ob.toString().trim());
        } else {
            binding.txtDetailOrdersBody.setText("Chưa có đơn hàng nào.");
        }

        if (d.recentAuditLogs != null && !d.recentAuditLogs.isEmpty()) {
            StringBuilder ab = new StringBuilder();
            for (AuditLogDto a : d.recentAuditLogs) {
                ab.append("• ").append(a.action)
                        .append(" (").append(a.actorRole != null ? a.actorRole : "").append("): ")
                        .append(a.oldValue != null ? a.oldValue : "").append(" -> ")
                        .append(a.newValue != null ? a.newValue : "").append("\n");
            }
            binding.txtDetailAuditBody.setText(ab.toString().trim());
        } else {
            binding.txtDetailAuditBody.setText("Chưa có nhật ký thay đổi.");
        }
    }

    private void showEditDialog() {
        if (currentDetail == null) return;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(40, 20, 40, 10);

        EditText edtName = new EditText(this);
        edtName.setHint("Họ và tên");
        edtName.setText(currentDetail.fullName != null ? currentDetail.fullName : "");

        EditText edtPhone = new EditText(this);
        edtPhone.setHint("Số điện thoại");
        edtPhone.setText(currentDetail.phone != null ? currentDetail.phone : "");

        box.addView(edtName);
        box.addView(edtPhone);

        new AlertDialog.Builder(this)
                .setTitle("Cập nhật thông tin tài khoản")
                .setView(box)
                .setPositiveButton("Lưu", (d, w) -> {
                    String fn = edtName.getText().toString().trim();
                    String ph = edtPhone.getText().toString().trim();
                    if (!fn.isEmpty()) {
                        viewModel.updateUserInfo(userId, fn, ph);
                    }
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void confirmToggleLock() {
        if (currentDetail == null) return;
        boolean locked = "LOCKED".equalsIgnoreCase(currentDetail.status);
        String nextStatus = locked ? "ACTIVE" : "LOCKED";
        new AlertDialog.Builder(this)
                .setTitle(locked ? "Mở khóa tài khoản" : "Khóa tài khoản")
                .setMessage((locked ? "Mở khóa " : "Khóa truy cập của ") + currentDetail.email + "?")
                .setPositiveButton("Xác nhận", (d, w) -> viewModel.updateLockStatusById(userId, nextStatus))
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void confirmToggleRole(String roleName) {
        if (currentDetail == null) return;
        boolean hasRole = currentDetail.roles != null && currentDetail.roles.contains(roleName);
        new AlertDialog.Builder(this)
                .setTitle(hasRole ? "Thu hồi quyền " + roleName : "Cấp quyền " + roleName)
                .setMessage((hasRole ? "Thu hồi quyền " : "Cấp quyền ") + roleName + " cho " + currentDetail.email + "?")
                .setPositiveButton("Xác nhận", (d, w) -> viewModel.toggleRoleForUser(userId, hasRole, roleName))
                .setNegativeButton("Hủy", null)
                .show();
    }

    private String extractInitials(String name) {
        if (name == null || name.isBlank()) return "ES";
        String[] parts = name.trim().split("\\s+");
        if (parts.length == 1) {
            return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase(Locale.ROOT);
        }
        return (parts[0].substring(0, 1) + parts[parts.length - 1].substring(0, 1)).toUpperCase(Locale.ROOT);
    }

    private void showStatus(String msg) {
        if (msg == null || msg.isBlank()) {
            binding.txtUserDetailStatusMsg.setVisibility(View.GONE);
        } else {
            binding.txtUserDetailStatusMsg.setText(msg);
            binding.txtUserDetailStatusMsg.setVisibility(View.VISIBLE);
        }
    }
}
