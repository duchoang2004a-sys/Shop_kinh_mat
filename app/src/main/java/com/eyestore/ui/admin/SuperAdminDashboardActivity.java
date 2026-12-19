package com.eyestore.ui.admin;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.eyestore.R;
import com.eyestore.core.constants.IntentKeys;
import com.eyestore.core.constants.RoleConstants;
import com.eyestore.core.network.SessionManager;
import com.eyestore.core.utils.CurrencyUtils;
import com.eyestore.data.model.AddressDto;
import com.eyestore.data.model.AnalyticsDto;
import com.eyestore.data.model.AuditLogDto;
import com.eyestore.data.model.CatalogMetadataDto;
import com.eyestore.data.model.OrderDto;
import com.eyestore.data.model.PaymentDto;
import com.eyestore.data.model.ProductDto;
import com.eyestore.data.model.UserDto;
import com.eyestore.data.repository.AuthRepository;
import com.eyestore.databinding.ActivitySuperAdminDashboardBinding;
import com.eyestore.databinding.ItemAdminSettingRowBinding;
import com.eyestore.databinding.ItemAuditLogRowBinding;
import com.eyestore.domain.rules.DashboardChartRules;
import com.eyestore.domain.rules.OrderFlowRules;
import com.eyestore.domain.rules.ProductSearchRules;
import com.eyestore.navigation.RoleNavigator;
import com.eyestore.ui.common.AnalyticsBarChartView;
import com.eyestore.ui.common.StatusDonutChartView;
import com.eyestore.ui.common.UiState;
import com.eyestore.ui.seller.SellerOrderApprovalAdapter;
import com.eyestore.ui.seller.SellerOrderDetailActivity;
import com.eyestore.ui.seller.SellerProductAdapter;
import com.eyestore.ui.seller.SellerProductFormActivity;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class SuperAdminDashboardActivity extends AppCompatActivity {
    private ActivitySuperAdminDashboardBinding binding;
    private AdminViewModel viewModel;
    private AdminUserRbacAdapter userAdapter;
    private SellerOrderApprovalAdapter orderAdapter;
    private SellerProductAdapter productAdapter;
    private AuditAdapter auditAdapter;
    private SettingsAdapter settingsAdapter;
    private CatalogAdapter catalogAdapter;
    private InfoActionAdapter infoActionAdapter;

    private String currentTab = "OVERVIEW";
    private int chartDays = 7;
    private String searchQuery = "";
    private String activeOrderFilter = "ALL";
    private String activeUserRoleFilter = null;
    private String activeUserStatusFilter = null;

    private List<OrderDto> allLoadedOrders = new ArrayList<>();
    private List<ProductDto> allLoadedProducts = new ArrayList<>();
    private Map<String, Object> latestBankConfig;
    private Map<String, Object> latestShippingRule;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!RoleConstants.SUPER_ADMIN.equals(SessionManager.getInstance(this).getPrimaryRole())) {
            RoleNavigator.navigateHome(this);
            finish();
            return;
        }

        binding = ActivitySuperAdminDashboardBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        viewModel = new ViewModelProvider(this).get(AdminViewModel.class);

        setupAdapters();
        setupListeners();
        observeViewModel();

        binding.adminBottomNavigation.setSelectedItemId(R.id.admin_nav_overview);
        switchSection("OVERVIEW");
    }

    private void setupAdapters() {
        userAdapter = new AdminUserRbacAdapter(new AdminUserRbacAdapter.RbacActionListener() {
            @Override
            public void onOpenDetail(UserDto user) {
                Intent intent = new Intent(SuperAdminDashboardActivity.this, AdminUserDetailActivity.class);
                intent.putExtra(IntentKeys.EXTRA_USER_ID, user.id);
                startActivity(intent);
            }

            @Override
            public void onEditUserInfo(UserDto user) {
                showEditUserInfoDialog(user);
            }

            @Override
            public void onToggleSeller(UserDto user) {
                confirmRoleToggle(user, "SELLER");
            }

            @Override
            public void onToggleAdmin(UserDto user) {
                confirmRoleToggle(user, "SUPER_ADMIN");
            }

            @Override
            public void onToggleLock(UserDto user) {
                confirmLockToggle(user);
            }

            @Override
            public void onDemoteToCustomer(UserDto user) {
                new AlertDialog.Builder(SuperAdminDashboardActivity.this)
                        .setTitle("Hạ quyền xuống Customer")
                        .setMessage("Thu hồi tất cả quyền Seller & Super Admin của " + user.email + "?")
                        .setPositiveButton("Xác nhận", (d, w) -> viewModel.demoteToCustomer(user))
                        .setNegativeButton("Hủy", null)
                        .show();
            }

            @Override
            public void onDeleteUser(UserDto user) {
                EditText reasonInput = new EditText(SuperAdminDashboardActivity.this);
                reasonInput.setHint("Nhập lý do xóa tài khoản (tùy chọn)");
                new AlertDialog.Builder(SuperAdminDashboardActivity.this)
                        .setTitle("Xóa tài khoản")
                        .setMessage("Xóa tài khoản " + user.email + " (Áp dụng thời gian lưu trữ retention)?")
                        .setView(reasonInput)
                        .setPositiveButton("Xác nhận xóa", (d, w) -> {
                            String reason = reasonInput.getText().toString().trim();
                            viewModel.deleteUser(user, reason.isEmpty() ? "Admin deletion" : reason);
                        })
                        .setNegativeButton("Hủy", null)
                        .show();
            }
        });

        orderAdapter = new SellerOrderApprovalAdapter(new SellerOrderApprovalAdapter.ApprovalListener() {
            @Override
            public void onViewDetail(OrderDto order) {
                Intent detail = new Intent(SuperAdminDashboardActivity.this, SellerOrderDetailActivity.class);
                detail.putExtra(IntentKeys.EXTRA_ORDER_ID, order.id);
                startActivity(detail);
            }

            @Override
            public void onApprove(OrderDto order) { viewModel.approveOrder(order.id); }

            @Override
            public void onReject(OrderDto order) {
                EditText reasonInput = new EditText(SuperAdminDashboardActivity.this);
                reasonInput.setHint("Nhập lý do từ chối");
                new AlertDialog.Builder(SuperAdminDashboardActivity.this)
                        .setTitle("Từ chối đơn #" + order.orderCode)
                        .setView(reasonInput)
                        .setPositiveButton("Xác nhận", (d, w) -> {
                            String reason = reasonInput.getText().toString().trim();
                            if (!reason.isEmpty()) viewModel.rejectOrder(order.id, reason);
                        })
                        .setNegativeButton("Hủy", null)
                        .show();
            }

            @Override
            public void onAdvance(OrderDto order, String targetStatus) {
                viewModel.advanceFulfillment(order.id, targetStatus);
            }
        });

        productAdapter = new SellerProductAdapter(new SellerProductAdapter.ProductActionListener() {
            @Override
            public void onEdit(ProductDto product) {
                Intent edit = new Intent(SuperAdminDashboardActivity.this, SellerProductFormActivity.class);
                edit.putExtra(IntentKeys.EXTRA_PRODUCT_ID, product.id);
                startActivity(edit);
            }

            @Override
            public void onDelete(ProductDto product) {
                new AlertDialog.Builder(SuperAdminDashboardActivity.this)
                        .setTitle("Ẩn sản phẩm")
                        .setMessage("Ẩn \"" + product.name + "\" khỏi gian hàng?")
                        .setPositiveButton("Xác nhận", (d, w) -> viewModel.deleteProduct(product.id))
                        .setNegativeButton("Hủy", null)
                        .show();
            }
        });

        auditAdapter = new AuditAdapter();
        settingsAdapter = new SettingsAdapter(this::showEditSettingDialog);
        catalogAdapter = new CatalogAdapter(new CatalogAdapter.CatalogActionListener() {
            @Override public void onEditCategory(CatalogMetadataDto.CategoryItem category) { showCategoryDialog(category); }
            @Override public void onEditBrand(CatalogMetadataDto.BrandItem brand) { showBrandDialog(brand); }
        });
        infoActionAdapter = new InfoActionAdapter(entry -> {
            if (entry.onClick != null) entry.onClick.run();
        });

        binding.recyclerAdminContent.setLayoutManager(new LinearLayoutManager(this));
        binding.recyclerAdminContent.setAdapter(userAdapter);
    }

    private void setupListeners() {
        binding.btnAdminLogout.setOnClickListener(v -> logoutAdmin());
        binding.btnAdminAddProduct.setOnClickListener(v ->
                startActivity(new Intent(this, SellerProductFormActivity.class)));

        binding.btnAdminToggleDays.setOnClickListener(v -> {
            chartDays = (chartDays == 7) ? 14 : 7;
            binding.btnAdminToggleDays.setText(chartDays + " ngày ▾");
            viewModel.loadAnalytics(chartDays);
        });

        binding.cardAdminKpiUsers.setOnClickListener(v ->
                binding.adminBottomNavigation.setSelectedItemId(R.id.admin_nav_users));
        binding.cardAdminKpiPending.setOnClickListener(v -> {
            activeOrderFilter = "PENDING_APPROVAL";
            binding.adminBottomNavigation.setSelectedItemId(R.id.admin_nav_orders);
        });
        binding.cardAdminKpiAlerts.setOnClickListener(v -> switchSection("PAYMENTS"));

        binding.txtAttentionLocked.setOnClickListener(v -> {
            activeUserRoleFilter = null;
            activeUserStatusFilter = "LOCKED";
            binding.adminBottomNavigation.setSelectedItemId(R.id.admin_nav_users);
        });
        binding.txtAttentionAnomalies.setOnClickListener(v -> switchSection("PAYMENTS"));
        binding.txtAttentionPendingOrders.setOnClickListener(v -> {
            activeOrderFilter = "PENDING_APPROVAL";
            binding.adminBottomNavigation.setSelectedItemId(R.id.admin_nav_orders);
        });

        binding.btnAdminFilter.setOnClickListener(v -> {
            if ("USERS".equals(currentTab)) showUserFilterDialog();
            else if ("ORDERS".equals(currentTab)) showOrderFilterDialog();
        });

        binding.edtAdminSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                searchQuery = s != null ? s.toString().trim() : "";
                if ("USERS".equals(currentTab)) {
                    viewModel.searchUsers(searchQuery, activeUserRoleFilter, activeUserStatusFilter);
                } else if ("ORDERS".equals(currentTab)) {
                    renderFilteredOrders();
                } else if ("PRODUCTS".equals(currentTab)) {
                    renderFilteredProducts();
                }
            }
        });

        binding.btnAddSetting.setOnClickListener(v -> showEditSettingDialog("", ""));
        binding.btnAddCategory.setOnClickListener(v -> showCategoryDialog(null));
        binding.btnAddBrand.setOnClickListener(v -> showBrandDialog(null));

        binding.adminBottomNavigation.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.admin_nav_overview) {
                switchSection("OVERVIEW");
                return true;
            }
            if (id == R.id.admin_nav_orders) {
                switchSection("ORDERS");
                return true;
            }
            if (id == R.id.admin_nav_users) {
                switchSection("USERS");
                return true;
            }
            if (id == R.id.admin_nav_products) {
                switchSection("PRODUCTS");
                return true;
            }
            if (id == R.id.admin_nav_more) {
                showMoreMenuDialog();
                return true;
            }
            return false;
        });
    }

    private void switchSection(String section) {
        currentTab = section;
        hideSubActions();
        boolean isOverview = "OVERVIEW".equals(section);
        binding.scrollAdminOverview.setVisibility(isOverview ? View.VISIBLE : View.GONE);
        binding.layoutAdminListPanel.setVisibility(isOverview ? View.GONE : View.VISIBLE);
        binding.btnAdminAddProduct.setVisibility("PRODUCTS".equals(section) ? View.VISIBLE : View.GONE);

        boolean showSearch = "USERS".equals(section) || "ORDERS".equals(section) || "PRODUCTS".equals(section);
        binding.layoutAdminSearchBar.setVisibility(showSearch ? View.VISIBLE : View.GONE);
        binding.btnAdminFilter.setVisibility(("USERS".equals(section) || "ORDERS".equals(section)) ? View.VISIBLE : View.GONE);

        switch (section) {
            case "OVERVIEW" -> {
                binding.txtAdminTitle.setText("Tổng quan hệ thống");
                binding.txtAdminStatus.setVisibility(View.GONE);
                viewModel.loadAnalytics(chartDays);
            }
            case "ORDERS" -> {
                binding.txtAdminTitle.setText("Quản lý đơn hàng");
                binding.edtAdminSearch.setHint("Tìm mã đơn, tên hoặc SĐT khách...");
                binding.btnAdminFilter.setText("Trạng thái ▼");
                binding.recyclerAdminContent.setAdapter(orderAdapter);
                viewModel.loadOrders();
            }
            case "USERS" -> {
                binding.txtAdminTitle.setText("Tài khoản & Phân quyền");
                binding.edtAdminSearch.setHint("Tìm tên, email hoặc SĐT...");
                binding.btnAdminFilter.setText("Bộ lọc ▼");
                binding.recyclerAdminContent.setAdapter(userAdapter);
                viewModel.searchUsers(searchQuery, activeUserRoleFilter, activeUserStatusFilter);
            }
            case "PRODUCTS" -> {
                binding.txtAdminTitle.setText("Sản phẩm hệ thống");
                binding.edtAdminSearch.setHint("Tìm tên kính, SKU, thương hiệu...");
                binding.recyclerAdminContent.setAdapter(productAdapter);
                viewModel.loadProducts();
            }
            case "BANK" -> {
                binding.txtAdminTitle.setText("Ngân hàng nhận VietQR");
                binding.btnEditActionPrimary.setVisibility(View.VISIBLE);
                binding.btnEditActionPrimary.setText("Cập nhật tài khoản ngân hàng VietQR");
                binding.btnEditActionPrimary.setOnClickListener(x -> showBankConfigDialog());
                binding.recyclerAdminContent.setAdapter(infoActionAdapter);
                viewModel.loadBankConfig();
            }
            case "SHIPPING" -> {
                binding.txtAdminTitle.setText("Kho, Ship & Vùng VN");
                binding.btnEditActionPrimary.setVisibility(View.VISIBLE);
                binding.btnEditActionPrimary.setText("Cập nhật quy tắc phí vận chuyển & Kho");
                binding.btnEditActionPrimary.setOnClickListener(x -> showShippingRuleDialog());
                binding.recyclerAdminContent.setAdapter(infoActionAdapter);
                viewModel.loadShippingAndZones();
            }
            case "PAYMENTS" -> {
                binding.txtAdminTitle.setText("Giám sát TT & Webhook");
                binding.recyclerAdminContent.setAdapter(infoActionAdapter);
                viewModel.loadPaymentMonitoring();
            }
            case "CATALOG" -> {
                binding.txtAdminTitle.setText("Danh mục & Thương hiệu");
                binding.layoutCatalogActions.setVisibility(View.VISIBLE);
                binding.recyclerAdminContent.setAdapter(catalogAdapter);
                viewModel.loadCatalog();
            }
            case "AUDIT" -> {
                binding.txtAdminTitle.setText("Nhật ký Audit Timeline");
                binding.recyclerAdminContent.setAdapter(auditAdapter);
                viewModel.loadAuditLogs();
            }
            case "SETTINGS" -> {
                binding.txtAdminTitle.setText("Cấu hình hệ thống");
                binding.btnAddSetting.setVisibility(View.VISIBLE);
                binding.recyclerAdminContent.setAdapter(settingsAdapter);
                viewModel.loadSettings();
            }
        }
    }

    private void showMoreMenuDialog() {
        final String[] items = {
                "Ngân hàng nhận VietQR",
                "Kho, Ship & Vùng VN",
                "Giám sát Thanh toán & Webhook",
                "Danh mục & Thương hiệu",
                "Nhật ký Audit Timeline",
                "Cấu hình hệ thống (Hotline, OTP...)",
                "Đăng xuất tài khoản"
        };
        new AlertDialog.Builder(this)
                .setTitle("Chức năng mở rộng Admin")
                .setItems(items, (d, idx) -> {
                    switch (idx) {
                        case 0 -> switchSection("BANK");
                        case 1 -> switchSection("SHIPPING");
                        case 2 -> switchSection("PAYMENTS");
                        case 3 -> switchSection("CATALOG");
                        case 4 -> switchSection("AUDIT");
                        case 5 -> switchSection("SETTINGS");
                        case 6 -> logoutAdmin();
                    }
                })
                .show();
    }

    private void hideSubActions() {
        binding.btnAddSetting.setVisibility(View.GONE);
        binding.layoutCatalogActions.setVisibility(View.GONE);
        binding.btnEditActionPrimary.setVisibility(View.GONE);
    }

    private void observeViewModel() {
        viewModel.getAnalyticsState().observe(this, state -> {
            if (state != null && state.status == UiState.Status.SUCCESS && state.data != null) {
                bindOverviewAnalytics(state.data);
            } else if (state != null && state.status == UiState.Status.ERROR && state.message != null) {
                showStatus(state.message);
            }
        });

        viewModel.getOrdersState().observe(this, state -> {
            if (!"ORDERS".equals(currentTab) || state == null) return;
            if (state.status == UiState.Status.SUCCESS && state.data != null) {
                allLoadedOrders = new ArrayList<>(state.data);
                renderFilteredOrders();
            } else if (state.status == UiState.Status.EMPTY) {
                allLoadedOrders.clear();
                orderAdapter.submitList(null);
                showStatus("Chưa có đơn hàng nào.");
            } else if (state.message != null) {
                showStatus(state.message);
            }
        });

        viewModel.getProductsState().observe(this, state -> {
            if (!"PRODUCTS".equals(currentTab) || state == null) return;
            if (state.status == UiState.Status.SUCCESS && state.data != null) {
                allLoadedProducts = new ArrayList<>(state.data);
                renderFilteredProducts();
            } else if (state.message != null) {
                showStatus(state.message);
            }
        });

        viewModel.getUsersState().observe(this, state -> {
            if (!"USERS".equals(currentTab)) return;
            if (state != null && state.status == UiState.Status.SUCCESS && state.data != null) {
                userAdapter.submitList(state.data);
                showStatus("Hiển thị " + state.data.size() + " tài khoản");
            } else if (state != null && state.message != null) {
                showStatus(state.message);
            }
        });

        viewModel.getBankConfigState().observe(this, cfg -> {
            latestBankConfig = cfg;
            if (!"BANK".equals(currentTab) || cfg == null) return;
            List<InfoEntry> list = new ArrayList<>();
            list.add(new InfoEntry("Ngân hàng nhận VietQR",
                    cfg.get("bankName") + " (BIN: " + cfg.get("bankBin") + ")",
                    this::showBankConfigDialog));
            list.add(new InfoEntry("Số tài khoản & Chủ TK",
                    cfg.get("accountNumber") + " — " + cfg.get("accountName"),
                    this::showBankConfigDialog));
            list.add(new InfoEntry("Chế độ & Thời hạn QR",
                    "Chế độ: " + cfg.get("providerMode") + " • TTL: " + cfg.get("qrTtlMinutes") + " phút",
                    this::showBankConfigDialog));
            infoActionAdapter.submitList(list);
            showStatus("Cấu hình tài khoản nhận VietQR (Chỉ SUPER_ADMIN được sửa)");
        });

        viewModel.getShippingRuleState().observe(this, rule -> {
            latestShippingRule = rule;
            if ("SHIPPING".equals(currentTab)) renderShippingTab();
        });
        viewModel.getAdminProvincesState().observe(this, provs -> {
            if ("SHIPPING".equals(currentTab)) renderShippingTab();
        });
        viewModel.getAdminPaymentsState().observe(this, payments -> {
            if ("PAYMENTS".equals(currentTab)) renderPaymentsTab();
        });
        viewModel.getAnomalyPaymentsState().observe(this, list -> {
            if ("PAYMENTS".equals(currentTab)) renderPaymentsTab();
        });
        viewModel.getWebhookEventsState().observe(this, list -> {
            if ("PAYMENTS".equals(currentTab)) renderPaymentsTab();
        });

        viewModel.getCatalogState().observe(this, state -> {
            if (!"CATALOG".equals(currentTab)) return;
            if (state != null && state.status == UiState.Status.SUCCESS && state.data != null) {
                catalogAdapter.submitCatalog(state.data);
                int catCount = state.data.categories != null ? state.data.categories.size() : 0;
                int brandCount = state.data.brands != null ? state.data.brands.size() : 0;
                showStatus("Danh mục: " + catCount + " • Thương hiệu: " + brandCount);
            } else if (state != null && state.message != null) {
                showStatus(state.message);
            }
        });

        viewModel.getAuditState().observe(this, state -> {
            if (!"AUDIT".equals(currentTab)) return;
            if (state != null && state.status == UiState.Status.SUCCESS && state.data != null) {
                auditAdapter.submitList(state.data);
                showStatus("Nhật ký kiểm toán: " + state.data.size() + " sự kiện");
            } else if (state != null && state.message != null) {
                showStatus(state.message);
            }
        });

        viewModel.getSettingsState().observe(this, state -> {
            if (!"SETTINGS".equals(currentTab)) return;
            if (state != null && state.status == UiState.Status.SUCCESS && state.data != null) {
                settingsAdapter.submitList(state.data);
                showStatus("Cấu hình hệ thống: " + state.data.size() + " khóa");
            } else if (state != null && state.message != null) {
                showStatus(state.message);
            }
        });

        viewModel.getStatusMessage().observe(this, this::showStatus);
    }

    private void bindOverviewAnalytics(AnalyticsDto dto) {
        binding.txtAdminKpiUsersVal.setText(dto.totalUsers + " / " + dto.lockedUsers);
        binding.txtAdminKpiPendingVal.setText(dto.pendingOrders + " / " + dto.totalOrders);
        binding.txtAdminKpiRevLabel.setText("Doanh thu (" + chartDays + " ngày)");
        binding.txtAdminKpiRevVal.setText(DashboardChartRules.formatCompactVnd(
                dto.periodRevenue != null ? dto.periodRevenue : dto.revenue));
        long alerts = dto.lowStock + dto.outOfStock + dto.anomalyPaymentsCount;
        binding.txtAdminKpiAlertsVal.setText(String.valueOf(alerts));

        binding.txtAttentionLocked.setText("• Tài khoản đang khóa: " + dto.lockedUsers + " (chạm để quản lý)");
        binding.txtAttentionAnomalies.setText("• Thanh toán bất thường: " + dto.anomalyPaymentsCount + " (chạm để kiểm tra)");
        binding.txtAttentionPendingOrders.setText("• Đơn hàng chờ duyệt: " + dto.pendingOrders + " (chạm để xử lý)");

        List<AnalyticsBarChartView.BarEntry> bars = new ArrayList<>();
        if (dto.revenueSeries != null) {
            for (AnalyticsDto.RevenuePoint pt : dto.revenueSeries) {
                bars.add(new AnalyticsBarChartView.BarEntry(pt.label, pt.revenue));
            }
        }
        binding.chartAdminRevenue.setEntries(bars);

        List<StatusDonutChartView.Slice> slices = new ArrayList<>();
        if (dto.ordersByStatus != null && !dto.ordersByStatus.isEmpty()) {
            for (AnalyticsDto.StatusSlice sl : dto.ordersByStatus) {
                slices.add(new StatusDonutChartView.Slice(sl.label, sl.count, colorForSlice(sl.key)));
            }
        }
        binding.chartAdminStatusDonut.setSlices(slices);
    }

    private int colorForSlice(String key) {
        if (key == null) return R.color.eyestore_chart_slate;
        return switch (key) {
            case "PENDING_APPROVAL" -> R.color.eyestore_chart_amber;
            case "APPROVED_AWAITING_PAYMENT", "PAYMENT_PROCESSING" -> R.color.eyestore_chart_purple;
            case "PAID", "PROCESSING" -> R.color.eyestore_chart_blue;
            case "SHIPPING" -> R.color.eyestore_chart_teal;
            case "DELIVERED" -> R.color.eyestore_chart_sage;
            default -> R.color.eyestore_chart_coral;
        };
    }

    private void renderFilteredOrders() {
        List<OrderDto> byStatus = OrderFlowRules.filterOrders(allLoadedOrders, activeOrderFilter);
        String q = ProductSearchRules.normalizeText(searchQuery);
        List<OrderDto> out = new ArrayList<>();
        for (OrderDto o : byStatus) {
            if (q.isEmpty()) {
                out.add(o);
                continue;
            }
            String hay = ProductSearchRules.normalizeText(
                    (o.orderCode != null ? o.orderCode : "")
                            + " " + (o.shippingAddress != null ? o.shippingAddress.recipientName : "")
                            + " " + (o.shippingAddress != null ? o.shippingAddress.recipientPhone : "")
            );
            if (hay.contains(q)) out.add(o);
        }
        orderAdapter.submitList(out);
        showStatus("Đơn hàng: " + out.size() + "/" + allLoadedOrders.size());
    }

    private void renderFilteredProducts() {
        List<ProductDto> filtered = ProductSearchRules.filterOffline(
                allLoadedProducts, searchQuery, null, null, null, null, null,
                null, null, false, false, "newest"
        );
        productAdapter.submitList(filtered);
        showStatus("Sản phẩm hệ thống: " + filtered.size() + "/" + allLoadedProducts.size());
    }

    private void showUserFilterDialog() {
        final String[] options = {
                "Tất cả tài khoản",
                "Chỉ Khách hàng (CUSTOMER)",
                "Chỉ Nhân viên (SELLER)",
                "Chỉ Super Admin",
                "Đang hoạt động (ACTIVE)",
                "Đang bị khóa (LOCKED)"
        };
        new AlertDialog.Builder(this)
                .setTitle("Lọc danh sách tài khoản")
                .setItems(options, (d, idx) -> {
                    activeUserRoleFilter = null;
                    activeUserStatusFilter = null;
                    switch (idx) {
                        case 1 -> activeUserRoleFilter = "CUSTOMER";
                        case 2 -> activeUserRoleFilter = "SELLER";
                        case 3 -> activeUserRoleFilter = "SUPER_ADMIN";
                        case 4 -> activeUserStatusFilter = "ACTIVE";
                        case 5 -> activeUserStatusFilter = "LOCKED";
                    }
                    binding.btnAdminFilter.setText(idx == 0 ? "Bộ lọc ▼" : options[idx] + " ▼");
                    viewModel.searchUsers(searchQuery, activeUserRoleFilter, activeUserStatusFilter);
                })
                .show();
    }

    private void showOrderFilterDialog() {
        final String[] labels = {"Tất cả", "Chờ duyệt", "Chờ TT", "Đang xử lý", "Đã giao", "Đã từ chối / Hủy"};
        final String[] keys = {"ALL", "PENDING_APPROVAL", "APPROVED_AWAITING_PAYMENT", "IN_PROGRESS", "DELIVERED", "CLOSED"};
        new AlertDialog.Builder(this)
                .setTitle("Lọc đơn hàng")
                .setItems(labels, (d, idx) -> {
                    activeOrderFilter = keys[idx];
                    binding.btnAdminFilter.setText(labels[idx] + " ▼");
                    renderFilteredOrders();
                })
                .show();
    }

    private void confirmLockToggle(UserDto user) {
        boolean locked = "LOCKED".equalsIgnoreCase(user.status);
        new AlertDialog.Builder(this)
                .setTitle(locked ? "Mở khóa tài khoản" : "Khóa tài khoản")
                .setMessage((locked ? "Mở khóa " : "Khóa đăng nhập của ") + user.fullName + " (" + user.email + ")?")
                .setPositiveButton("Xác nhận", (d, w) -> viewModel.toggleLockStatus(user))
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void confirmRoleToggle(UserDto user, String roleName) {
        boolean hasRole = user.roles != null && user.roles.contains(roleName);
        new AlertDialog.Builder(this)
                .setTitle((hasRole ? "Thu hồi quyền " : "Cấp quyền ") + roleName)
                .setMessage((hasRole ? "Thu hồi quyền " : "Cấp quyền ") + roleName + " cho " + user.email + "?")
                .setPositiveButton("Xác nhận", (d, w) -> {
                    if ("SELLER".equals(roleName)) viewModel.toggleSellerRole(user);
                    else viewModel.toggleAdminRole(user);
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void showEditUserInfoDialog(UserDto user) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(40, 20, 40, 10);

        EditText edtName = new EditText(this);
        edtName.setHint("Họ và tên");
        edtName.setText(user.fullName != null ? user.fullName : "");

        EditText edtPhone = new EditText(this);
        edtPhone.setHint("Số điện thoại");
        edtPhone.setText(user.phone != null ? user.phone : "");

        box.addView(edtName);
        box.addView(edtPhone);

        new AlertDialog.Builder(this)
                .setTitle("Sửa thông tin: " + user.email)
                .setView(box)
                .setPositiveButton("Lưu", (d, w) -> {
                    String fn = edtName.getText().toString().trim();
                    String ph = edtPhone.getText().toString().trim();
                    if (!fn.isEmpty()) viewModel.updateUserInfo(user.id, fn, ph);
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void showStatus(String msg) {
        if (msg == null || msg.isBlank()) {
            binding.txtAdminStatus.setVisibility(View.GONE);
        } else {
            binding.txtAdminStatus.setText(msg);
            binding.txtAdminStatus.setVisibility(View.VISIBLE);
        }
    }

    private void logoutAdmin() {
        new AuthRepository(this).logout();
        RoleNavigator.navigateHome(this);
        finish();
    }

    private void renderShippingTab() {
        List<InfoEntry> list = new ArrayList<>();
        if (latestShippingRule != null) {
            list.add(new InfoEntry(
                    "Kho mặc định & Quy tắc Haversine",
                    latestShippingRule.get("warehouseName") + " ("
                            + latestShippingRule.get("warehouseLat") + ", " + latestShippingRule.get("warehouseLng")
                            + ")\nBase: " + latestShippingRule.get("baseFee")
                            + " | Giảm ship: " + latestShippingRule.get("shippingDiscountAmount")
                            + " | FreeShip >= " + latestShippingRule.get("freeShippingThreshold"),
                    this::showShippingRuleDialog
            ));
        }
        List<AddressDto.VnProvinceDto> provinces = viewModel.getAdminProvincesState().getValue();
        if (provinces != null) {
            for (AddressDto.VnProvinceDto p : provinces) {
                list.add(new InfoEntry(
                        (p.isActive ? "[BẬT] " : "[TẮT] ") + p.name + " [" + p.code + "]",
                        "Vùng: " + p.regionZone + " • Phụ phí: " + CurrencyUtils.formatVnd(p.surcharge),
                        () -> showProvinceZoneDialog(p)
                ));
            }
        }
        infoActionAdapter.submitList(list);
        showStatus("Quản lý Kho, Phí vận chuyển & Vùng giao hàng Việt Nam");
    }

    private void renderPaymentsTab() {
        List<InfoEntry> list = new ArrayList<>();
        List<PaymentDto> anomalies = viewModel.getAnomalyPaymentsState().getValue();
        if (anomalies != null && !anomalies.isEmpty()) {
            for (PaymentDto p : anomalies) {
                list.add(new InfoEntry(
                        "⚠ BẤT THƯỜNG: " + p.id + " (" + CurrencyUtils.formatVnd(p.amount) + ")",
                        "Đơn: " + p.orderId + " • Lý do: " + p.anomalyReason,
                        null
                ));
            }
        }
        List<PaymentDto> payments = viewModel.getAdminPaymentsState().getValue();
        if (payments != null) {
            for (PaymentDto p : payments) {
                String label = (p.orderCode != null ? "#" + p.orderCode : p.orderId)
                        + " • " + CurrencyUtils.formatVnd(p.amount)
                        + " [" + p.status + "]";
                String detail = OrderFlowRules.formatProviderLabel(p.provider)
                        + " (" + p.providerMode + ")"
                        + (p.qrReference != null ? "\nNội dung CK: " + p.qrReference : "")
                        + (p.bankTransactionRef != null ? " • Bút toán: " + p.bankTransactionRef : "");
                list.add(new InfoEntry(label, detail, () -> {
                    if ("BANK_TRANSFER_QR".equals(p.provider) && "PENDING".equals(p.status)) {
                        showAdminManualConfirmDialog(p);
                    }
                }));
            }
        }
        List<Map<String, Object>> webhooks = viewModel.getWebhookEventsState().getValue();
        if (webhooks != null) {
            for (Map<String, Object> w : webhooks) {
                list.add(new InfoEntry(
                        "[Webhook] " + w.get("provider") + " • Event " + w.get("eventId"),
                        "SignatureValid=" + w.get("signatureValid") + " • Status=" + w.get("status"),
                        null
                ));
            }
        }
        infoActionAdapter.submitList(list);
        int pCount = payments != null ? payments.size() : 0;
        int aCount = anomalies != null ? anomalies.size() : 0;
        int wCount = webhooks != null ? webhooks.size() : 0;
        showStatus("Giám sát: " + pCount + " giao dịch • " + aCount + " bất thường • " + wCount + " webhook");
    }

    private void showBankConfigDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(40, 20, 40, 10);

        EditText edtBin = new EditText(this);
        edtBin.setHint("Bank BIN (VD: 970436 cho Vietcombank)");
        EditText edtBankName = new EditText(this);
        edtBankName.setHint("Tên ngân hàng (VD: Vietcombank)");
        EditText edtAccNo = new EditText(this);
        edtAccNo.setHint("Số tài khoản nhận tiền");
        EditText edtAccName = new EditText(this);
        edtAccName.setHint("Tên chủ tài khoản (VIẾT HOA KHÔNG DẤU)");
        EditText edtTtl = new EditText(this);
        edtTtl.setHint("Thời hạn mã QR (phút)");
        edtTtl.setInputType(InputType.TYPE_CLASS_NUMBER);

        if (latestBankConfig != null) {
            edtBin.setText(str(latestBankConfig.get("bankBin")));
            edtBankName.setText(str(latestBankConfig.get("bankName")));
            edtAccNo.setText(str(latestBankConfig.get("accountNumber")));
            edtAccName.setText(str(latestBankConfig.get("accountName")));
            Object ttl = latestBankConfig.get("qrTtlMinutes");
            edtTtl.setText(ttl != null ? String.valueOf(((Number) ttl).intValue()) : "15");
        }

        box.addView(edtBin);
        box.addView(edtBankName);
        box.addView(edtAccNo);
        box.addView(edtAccName);
        box.addView(edtTtl);

        new AlertDialog.Builder(this)
                .setTitle("Cấu hình tài khoản ngân hàng nhận VietQR")
                .setView(box)
                .setPositiveButton("Lưu cấu hình", (d, w) -> {
                    Map<String, Object> body = new HashMap<>();
                    body.put("bankBin", edtBin.getText().toString().trim());
                    body.put("bankName", edtBankName.getText().toString().trim());
                    body.put("accountNumber", edtAccNo.getText().toString().trim());
                    body.put("accountName", edtAccName.getText().toString().trim());
                    try {
                        body.put("qrTtlMinutes", Integer.parseInt(edtTtl.getText().toString().trim()));
                    } catch (NumberFormatException ignored) {
                        body.put("qrTtlMinutes", 15);
                    }
                    viewModel.updateBankConfig(body);
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void showShippingRuleDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(40, 20, 40, 10);

        EditText edtWhLat = new EditText(this);
        edtWhLat.setHint("Vĩ độ kho (Warehouse Lat)");
        EditText edtWhLng = new EditText(this);
        edtWhLng.setHint("Kinh độ kho (Warehouse Lng)");
        EditText edtBase = new EditText(this);
        edtBase.setHint("Phí cơ bản (VND)");
        EditText edtDiscount = new EditText(this);
        edtDiscount.setHint("Giảm phí ship (VND)");
        EditText edtFreeThreshold = new EditText(this);
        edtFreeThreshold.setHint("Ngưỡng FreeShip (VND)");

        if (latestShippingRule != null) {
            edtWhLat.setText(str(latestShippingRule.get("warehouseLat")));
            edtWhLng.setText(str(latestShippingRule.get("warehouseLng")));
            edtBase.setText(str(latestShippingRule.get("baseFee")));
            edtDiscount.setText(str(latestShippingRule.get("shippingDiscountAmount")));
            edtFreeThreshold.setText(str(latestShippingRule.get("freeShippingThreshold")));
        }

        box.addView(edtWhLat);
        box.addView(edtWhLng);
        box.addView(edtBase);
        box.addView(edtDiscount);
        box.addView(edtFreeThreshold);

        new AlertDialog.Builder(this)
                .setTitle("Cấu hình Kho & Phí vận chuyển")
                .setView(box)
                .setPositiveButton("Lưu", (d, w) -> {
                    Map<String, Object> body = new HashMap<>();
                    try { body.put("warehouseLat", Double.parseDouble(edtWhLat.getText().toString().trim())); } catch (Exception ignored) {}
                    try { body.put("warehouseLng", Double.parseDouble(edtWhLng.getText().toString().trim())); } catch (Exception ignored) {}
                    try { body.put("baseFee", Double.parseDouble(edtBase.getText().toString().trim())); } catch (Exception ignored) {}
                    try { body.put("shippingDiscountAmount", Double.parseDouble(edtDiscount.getText().toString().trim())); } catch (Exception ignored) {}
                    try { body.put("freeShippingThreshold", Double.parseDouble(edtFreeThreshold.getText().toString().trim())); } catch (Exception ignored) {}
                    viewModel.updateShippingRule(body);
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void showProvinceZoneDialog(AddressDto.VnProvinceDto p) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(40, 20, 40, 10);

        CheckBox chkActive = new CheckBox(this);
        chkActive.setText("Cho phép giao hàng tới " + p.name);
        chkActive.setChecked(p.isActive);

        EditText edtSurcharge = new EditText(this);
        edtSurcharge.setHint("Phụ phí vùng (VND)");
        edtSurcharge.setInputType(InputType.TYPE_CLASS_NUMBER);
        edtSurcharge.setText(p.surcharge != null ? p.surcharge.toPlainString() : "0");

        box.addView(chkActive);
        box.addView(edtSurcharge);

        new AlertDialog.Builder(this)
                .setTitle("Cấu hình vùng: " + p.name)
                .setView(box)
                .setPositiveButton("Lưu", (d, w) -> {
                    Double surcharge = null;
                    try { surcharge = Double.parseDouble(edtSurcharge.getText().toString().trim()); } catch (Exception ignored) {}
                    viewModel.updateProvinceZone(p.code, chkActive.isChecked(), surcharge);
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void showAdminManualConfirmDialog(PaymentDto p) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(40, 20, 40, 10);

        EditText edtRef = new EditText(this);
        edtRef.setHint("Mã bút toán ngân hàng (Bắt buộc)");
        EditText edtNote = new EditText(this);
        edtNote.setHint("Ghi chú xác nhận Admin");

        box.addView(edtRef);
        box.addView(edtNote);

        new AlertDialog.Builder(this)
                .setTitle("Admin xác nhận VietQR " + CurrencyUtils.formatVnd(p.amount))
                .setView(box)
                .setPositiveButton("Xác nhận PAID", (d, w) -> {
                    String ref = edtRef.getText().toString().trim();
                    if (ref.length() >= 3) {
                        BigDecimal amt = p.amount != null ? p.amount : BigDecimal.ZERO;
                        viewModel.confirmManualPayment(p.id, ref, amt, edtNote.getText().toString().trim());
                    }
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void showCategoryDialog(CatalogMetadataDto.CategoryItem existing) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(40, 20, 40, 10);

        EditText edtSlug = new EditText(this);
        edtSlug.setHint("Slug (VD: polarized-sun)");
        if (existing != null) edtSlug.setText(existing.slug);

        EditText edtName = new EditText(this);
        edtName.setHint("Tên danh mục");
        if (existing != null) edtName.setText(existing.name);

        box.addView(edtSlug);
        box.addView(edtName);

        new AlertDialog.Builder(this)
                .setTitle(existing == null ? "Thêm danh mục mới" : "Sửa danh mục")
                .setView(box)
                .setPositiveButton("Lưu", (d, w) -> {
                    String slug = edtSlug.getText().toString().trim();
                    String name = edtName.getText().toString().trim();
                    if (!slug.isEmpty() && !name.isEmpty()) {
                        viewModel.saveCategory(existing != null ? existing.id : null, slug, name);
                    }
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void showBrandDialog(CatalogMetadataDto.BrandItem existing) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(40, 20, 40, 10);

        EditText edtName = new EditText(this);
        edtName.setHint("Tên thương hiệu");
        if (existing != null) edtName.setText(existing.name);

        EditText edtOrigin = new EditText(this);
        edtOrigin.setHint("Quốc gia xuất xứ (VD: Japan, Italy)");
        if (existing != null) {
            String country = existing.originCountry != null ? existing.originCountry : existing.country;
            edtOrigin.setText(country);
        }

        box.addView(edtName);
        box.addView(edtOrigin);

        new AlertDialog.Builder(this)
                .setTitle(existing == null ? "Thêm thương hiệu mới" : "Sửa thương hiệu")
                .setView(box)
                .setPositiveButton("Lưu", (d, w) -> {
                    String name = edtName.getText().toString().trim();
                    String origin = edtOrigin.getText().toString().trim();
                    if (!name.isEmpty()) {
                        viewModel.saveBrand(existing != null ? existing.id : null, name, origin);
                    }
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void showEditSettingDialog(String presetKey, String presetValue) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(40, 20, 40, 10);

        EditText edtKey = new EditText(this);
        edtKey.setHint("Khóa cấu hình (VD: store_hotline)");
        edtKey.setText(presetKey);
        edtKey.setEnabled(presetKey == null || presetKey.isEmpty());

        EditText edtVal = new EditText(this);
        edtVal.setHint("Giá trị mới");
        edtVal.setText(presetValue);

        box.addView(edtKey);
        box.addView(edtVal);

        new AlertDialog.Builder(this)
                .setTitle("Cấu hình hệ thống")
                .setView(box)
                .setPositiveButton("Lưu", (d, w) -> {
                    String k = edtKey.getText().toString().trim();
                    String val = edtVal.getText().toString().trim();
                    if (!k.isEmpty() && !val.isEmpty()) {
                        viewModel.updateSetting(k, val);
                    }
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private static String str(Object o) {
        return o != null ? String.valueOf(o) : "";
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (viewModel != null) {
            if ("OVERVIEW".equals(currentTab)) viewModel.loadAnalytics(chartDays);
            else if ("USERS".equals(currentTab)) viewModel.searchUsers(searchQuery, activeUserRoleFilter, activeUserStatusFilter);
            else if ("ORDERS".equals(currentTab)) viewModel.loadOrders();
            else if ("PRODUCTS".equals(currentTab)) viewModel.loadProducts();
        }
    }

    private static class InfoEntry {
        final String title;
        final String subtitle;
        final Runnable onClick;
        InfoEntry(String title, String subtitle, Runnable onClick) {
            this.title = title;
            this.subtitle = subtitle;
            this.onClick = onClick;
        }
    }

    private static class InfoActionAdapter extends RecyclerView.Adapter<InfoActionAdapter.VH> {
        interface OnAction { void onRun(InfoEntry entry); }
        private final List<InfoEntry> items = new ArrayList<>();
        private final OnAction listener;

        InfoActionAdapter(OnAction listener) { this.listener = listener; }

        void submitList(List<InfoEntry> list) {
            items.clear();
            if (list != null) items.addAll(list);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemAdminSettingRowBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int pos) {
            InfoEntry e = items.get(pos);
            holder.rowBinding.txtSettingKey.setText(e.title);
            holder.rowBinding.txtSettingValue.setText(e.subtitle);
            holder.rowBinding.btnEditSetting.setVisibility(e.onClick != null ? View.VISIBLE : View.GONE);
            holder.rowBinding.btnEditSetting.setText("Thao tác");
            holder.rowBinding.btnEditSetting.setOnClickListener(v -> listener.onRun(e));
        }

        @Override
        public int getItemCount() { return items.size(); }

        static class VH extends RecyclerView.ViewHolder {
            final ItemAdminSettingRowBinding rowBinding;
            VH(ItemAdminSettingRowBinding rowBinding) { super(rowBinding.getRoot()); this.rowBinding = rowBinding; }
        }
    }

    private static class CatalogAdapter extends RecyclerView.Adapter<CatalogAdapter.VH> {
        interface CatalogActionListener {
            void onEditCategory(CatalogMetadataDto.CategoryItem category);
            void onEditBrand(CatalogMetadataDto.BrandItem brand);
        }

        private static class Entry {
            final CatalogMetadataDto.CategoryItem category;
            final CatalogMetadataDto.BrandItem brand;
            Entry(CatalogMetadataDto.CategoryItem c) { this.category = c; this.brand = null; }
            Entry(CatalogMetadataDto.BrandItem b) { this.category = null; this.brand = b; }
        }

        private final List<Entry> entries = new ArrayList<>();
        private final CatalogActionListener listener;

        CatalogAdapter(CatalogActionListener listener) { this.listener = listener; }

        void submitCatalog(CatalogMetadataDto dto) {
            entries.clear();
            if (dto != null && dto.categories != null) {
                for (CatalogMetadataDto.CategoryItem c : dto.categories) entries.add(new Entry(c));
            }
            if (dto != null && dto.brands != null) {
                for (CatalogMetadataDto.BrandItem b : dto.brands) entries.add(new Entry(b));
            }
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemAdminSettingRowBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int pos) {
            Entry e = entries.get(pos);
            if (e.category != null) {
                holder.rowBinding.txtSettingKey.setText("[Danh mục] " + e.category.name);
                holder.rowBinding.txtSettingValue.setText("ID: " + e.category.id + " • Slug: " + e.category.slug);
                holder.rowBinding.btnEditSetting.setVisibility(View.VISIBLE);
                holder.rowBinding.btnEditSetting.setOnClickListener(v -> listener.onEditCategory(e.category));
            } else if (e.brand != null) {
                String origin = e.brand.originCountry != null ? e.brand.originCountry : e.brand.country;
                holder.rowBinding.txtSettingKey.setText("[Thương hiệu] " + e.brand.name);
                holder.rowBinding.txtSettingValue.setText("ID: " + e.brand.id + " • Xuất xứ: " + (origin != null ? origin : "-"));
                holder.rowBinding.btnEditSetting.setVisibility(View.VISIBLE);
                holder.rowBinding.btnEditSetting.setOnClickListener(v -> listener.onEditBrand(e.brand));
            }
        }

        @Override
        public int getItemCount() { return entries.size(); }

        static class VH extends RecyclerView.ViewHolder {
            final ItemAdminSettingRowBinding rowBinding;
            VH(ItemAdminSettingRowBinding rowBinding) { super(rowBinding.getRoot()); this.rowBinding = rowBinding; }
        }
    }

    private static class AuditAdapter extends RecyclerView.Adapter<AuditAdapter.VH> {
        private final List<AuditLogDto> list = new ArrayList<>();
        void submitList(List<AuditLogDto> items) {
            list.clear();
            if (items != null) list.addAll(items);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemAuditLogRowBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int pos) {
            AuditLogDto a = list.get(pos);
            holder.auditBinding.txtAuditAction.setText(a.action + " • " + a.targetType + ":" + a.targetId);
            holder.auditBinding.txtAuditTime.setText(a.createdAt != null && a.createdAt.length() >= 16
                    ? a.createdAt.substring(0, 16).replace("T", " ") : "");
            holder.auditBinding.txtAuditDetail.setText("Actor: " + a.actorRole + " | " + a.oldValue + " -> " + a.newValue);
        }

        @Override
        public int getItemCount() { return list.size(); }

        static class VH extends RecyclerView.ViewHolder {
            final ItemAuditLogRowBinding auditBinding;
            VH(ItemAuditLogRowBinding auditBinding) { super(auditBinding.getRoot()); this.auditBinding = auditBinding; }
        }
    }

    private static class SettingsAdapter extends RecyclerView.Adapter<SettingsAdapter.VH> {
        interface EditSettingListener { void onEdit(String key, String value); }
        private final List<Map<String, Object>> list = new ArrayList<>();
        private final EditSettingListener listener;

        SettingsAdapter(EditSettingListener listener) { this.listener = listener; }

        void submitList(List<Map<String, Object>> items) {
            list.clear();
            if (items != null) list.addAll(items);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemAdminSettingRowBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int pos) {
            Map<String, Object> row = list.get(pos);
            String key = row.get("settingKey") != null ? String.valueOf(row.get("settingKey")) : "";
            String val = row.get("settingValue") != null ? String.valueOf(row.get("settingValue")) : "";
            holder.settingBinding.txtSettingKey.setText(key);
            holder.settingBinding.txtSettingValue.setText(val);
            holder.settingBinding.btnEditSetting.setVisibility(View.VISIBLE);
            holder.settingBinding.btnEditSetting.setOnClickListener(v -> listener.onEdit(key, val));
        }

        @Override
        public int getItemCount() { return list.size(); }

        static class VH extends RecyclerView.ViewHolder {
            final ItemAdminSettingRowBinding settingBinding;
            VH(ItemAdminSettingRowBinding settingBinding) { super(settingBinding.getRoot()); this.settingBinding = settingBinding; }
        }
    }
}
