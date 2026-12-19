package com.eyestore.ui.seller;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.eyestore.R;
import com.eyestore.core.constants.IntentKeys;
import com.eyestore.core.constants.RoleConstants;
import com.eyestore.core.network.SessionManager;
import com.eyestore.core.utils.CurrencyUtils;
import com.eyestore.core.utils.ImageResourceMapper;
import com.eyestore.data.model.AnalyticsDto;
import com.eyestore.data.model.OrderDto;
import com.eyestore.data.model.ProductDto;
import com.eyestore.data.model.UserDto;
import com.eyestore.data.repository.AuthRepository;
import com.eyestore.databinding.ActivitySellerDashboardBinding;
import com.eyestore.domain.rules.DashboardChartRules;
import com.eyestore.domain.rules.OrderFlowRules;
import com.eyestore.domain.rules.ProductSearchRules;
import com.eyestore.navigation.RoleNavigator;
import com.eyestore.ui.common.AnalyticsBarChartView;
import com.eyestore.ui.common.StatusDonutChartView;
import com.eyestore.ui.common.UiState;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class SellerDashboardActivity extends AppCompatActivity {
    private static final int TAB_OVERVIEW = 0;
    private static final int TAB_ORDERS = 1;
    private static final int TAB_PRODUCTS = 2;
    private static final int TAB_INVENTORY = 3;
    private static final int TAB_ACCOUNT = 4;

    private ActivitySellerDashboardBinding binding;
    private SellerViewModel viewModel;
    private SellerOrderApprovalAdapter orderAdapter;
    private SellerProductAdapter productAdapter;
    private SellerInventoryAdapter inventoryAdapter;

    private int activeTab = TAB_OVERVIEW;
    private int chartDays = 7;
    private String activeOrderFilter = "ALL";
    private String searchQuery = "";
    private List<OrderDto> allLoadedOrders = new ArrayList<>();
    private List<ProductDto> allLoadedProducts = new ArrayList<>();
    private List<Map<String, Object>> allLoadedInventory = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String role = SessionManager.getInstance(this).getPrimaryRole();
        if (!RoleConstants.SELLER.equals(role) && !RoleConstants.SUPER_ADMIN.equals(role)) {
            RoleNavigator.navigateHome(this);
            finish();
            return;
        }

        binding = ActivitySellerDashboardBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        viewModel = new ViewModelProvider(this).get(SellerViewModel.class);

        setupAdapters();
        setupListeners();
        observeViewModel();

        binding.sellerBottomNavigation.setSelectedItemId(R.id.seller_nav_overview);
        switchTab(TAB_OVERVIEW);
        viewModel.loadAnalytics(chartDays);
    }

    private void setupAdapters() {
        orderAdapter = new SellerOrderApprovalAdapter(new SellerOrderApprovalAdapter.ApprovalListener() {
            @Override
            public void onViewDetail(OrderDto order) {
                Intent detail = new Intent(SellerDashboardActivity.this, SellerOrderDetailActivity.class);
                detail.putExtra(IntentKeys.EXTRA_ORDER_ID, order.id);
                startActivity(detail);
            }

            @Override
            public void onApprove(OrderDto order) {
                viewModel.approveOrder(order.id);
            }

            @Override
            public void onReject(OrderDto order) {
                EditText reasonInput = new EditText(SellerDashboardActivity.this);
                reasonInput.setHint("Nhập lý do từ chối");
                new AlertDialog.Builder(SellerDashboardActivity.this)
                        .setTitle("Từ chối đơn #" + order.orderCode)
                        .setView(reasonInput)
                        .setPositiveButton("Xác nhận", (d, w) -> {
                            String reason = reasonInput.getText().toString().trim();
                            if (!reason.isEmpty()) {
                                viewModel.rejectOrder(order.id, reason);
                            } else {
                                showStatus("Vui lòng nhập lý do từ chối đơn.");
                            }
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
                Intent editIntent = new Intent(SellerDashboardActivity.this, SellerProductFormActivity.class);
                editIntent.putExtra(IntentKeys.EXTRA_PRODUCT_ID, product.id);
                startActivity(editIntent);
            }

            @Override
            public void onDelete(ProductDto product) {
                new AlertDialog.Builder(SellerDashboardActivity.this)
                        .setTitle("Ẩn sản phẩm")
                        .setMessage("Ẩn \"" + product.name + "\" khỏi gian hàng?")
                        .setPositiveButton("Xác nhận", (d, w) -> viewModel.deleteProduct(product.id))
                        .setNegativeButton("Hủy", null)
                        .show();
            }
        });

        inventoryAdapter = new SellerInventoryAdapter((productId, currentStock) -> {
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(40, 20, 40, 10);

            EditText edtQty = new EditText(this);
            edtQty.setInputType(InputType.TYPE_CLASS_NUMBER);
            edtQty.setHint("Số lượng thực tồn mới");
            edtQty.setText(String.valueOf(currentStock));

            EditText edtReason = new EditText(this);
            edtReason.setHint("Lý do điều chỉnh kho");

            box.addView(edtQty);
            box.addView(edtReason);

            new AlertDialog.Builder(this)
                    .setTitle("Điều chỉnh kho: " + productId)
                    .setView(box)
                    .setPositiveButton("Cập nhật", (d, w) -> {
                        try {
                            int qty = Integer.parseInt(edtQty.getText().toString().trim());
                            String reason = edtReason.getText().toString().trim();
                            viewModel.adjustStock(productId, qty, reason);
                        } catch (NumberFormatException ignored) {
                            showStatus("Số lượng phải là số nguyên.");
                        }
                    })
                    .setNegativeButton("Hủy", null)
                    .show();
        });

        binding.recyclerSellerOrders.setLayoutManager(new LinearLayoutManager(this));
        binding.recyclerSellerOrders.setAdapter(orderAdapter);
    }

    private void setupListeners() {
        binding.btnAddProduct.setOnClickListener(v ->
                startActivity(new Intent(this, SellerProductFormActivity.class)));

        binding.btnSellerMenu.setOnClickListener(v -> {
            PopupMenu popup = new PopupMenu(this, v);
            popup.getMenu().add(0, 1, 0, "Lịch sử biến động kho");
            popup.getMenu().add(0, 2, 1, "Làm mới dữ liệu");
            popup.getMenu().add(0, 3, 2, "Đăng xuất");
            popup.setOnMenuItemClickListener(item -> {
                if (item.getItemId() == 1) {
                    viewModel.loadInventoryMovements();
                    return true;
                }
                if (item.getItemId() == 2) {
                    refreshActiveTab();
                    viewModel.loadAnalytics(chartDays);
                    return true;
                }
                if (item.getItemId() == 3) {
                    logoutSeller();
                    return true;
                }
                return false;
            });
            popup.show();
        });

        binding.btnSellerToggleDays.setOnClickListener(v -> {
            chartDays = (chartDays == 7) ? 14 : 7;
            binding.btnSellerToggleDays.setText(chartDays + " ngày ▾");
            binding.txtKpiRevLabel.setText("Doanh thu " + chartDays + " ngày");
            viewModel.loadAnalytics(chartDays);
        });

        binding.cardKpiPending.setOnClickListener(v -> {
            activeOrderFilter = "PENDING_APPROVAL";
            binding.btnSellerOrderFilterSheet.setText("Trạng thái: Chờ duyệt ▼");
            binding.sellerBottomNavigation.setSelectedItemId(R.id.seller_nav_orders);
        });

        binding.cardKpiInProgress.setOnClickListener(v -> {
            activeOrderFilter = "IN_PROGRESS";
            binding.btnSellerOrderFilterSheet.setText("Trạng thái: Đang xử lý ▼");
            binding.sellerBottomNavigation.setSelectedItemId(R.id.seller_nav_orders);
        });

        binding.cardKpiLowStock.setOnClickListener(v ->
                binding.sellerBottomNavigation.setSelectedItemId(R.id.seller_nav_inventory));

        binding.btnSellerOrderFilterSheet.setOnClickListener(v -> showOrderStatusFilterDialog());

        binding.edtSellerSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                searchQuery = s != null ? s.toString().trim() : "";
                renderActiveList();
            }
        });

        binding.btnViewMovements.setOnClickListener(v -> viewModel.loadInventoryMovements());
        binding.btnRefreshSeller.setOnClickListener(v -> {
            viewModel.loadAnalytics(chartDays);
            refreshActiveTab();
            showStatus("Đã làm mới dữ liệu cửa hàng.");
        });
        binding.btnSellerLogout.setOnClickListener(v -> logoutSeller());

        binding.sellerBottomNavigation.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.seller_nav_overview) {
                switchTab(TAB_OVERVIEW);
                return true;
            }
            if (id == R.id.seller_nav_orders) {
                switchTab(TAB_ORDERS);
                return true;
            }
            if (id == R.id.seller_nav_products) {
                switchTab(TAB_PRODUCTS);
                return true;
            }
            if (id == R.id.seller_nav_inventory) {
                switchTab(TAB_INVENTORY);
                return true;
            }
            if (id == R.id.seller_nav_account) {
                switchTab(TAB_ACCOUNT);
                return true;
            }
            return false;
        });
    }

    private void observeViewModel() {
        viewModel.getAnalyticsState().observe(this, state -> {
            if (state != null && state.status == UiState.Status.SUCCESS && state.data != null) {
                bindAnalytics(state.data);
            } else if (state != null && state.status == UiState.Status.ERROR && state.message != null) {
                showStatus(state.message);
            }
        });

        viewModel.getOrdersState().observe(this, state -> {
            if (state == null) return;
            if (state.status == UiState.Status.SUCCESS && state.data != null) {
                allLoadedOrders = new ArrayList<>(state.data);
                if (activeTab == TAB_ORDERS) renderFilteredOrders();
            } else if (state.status == UiState.Status.EMPTY) {
                allLoadedOrders.clear();
                if (activeTab == TAB_ORDERS) {
                    orderAdapter.submitList(null);
                    showStatus(state.message != null ? state.message : "Chưa có đơn hàng.");
                }
            } else if (state.message != null && activeTab == TAB_ORDERS) {
                showStatus(state.message);
            }
        });

        viewModel.getProductsState().observe(this, state -> {
            if (state == null) return;
            if (state.status == UiState.Status.SUCCESS && state.data != null) {
                allLoadedProducts = new ArrayList<>(state.data);
                if (activeTab == TAB_PRODUCTS) renderFilteredProducts();
            } else if (state.message != null && activeTab == TAB_PRODUCTS) {
                showStatus(state.message);
            }
        });

        viewModel.getInventoryState().observe(this, state -> {
            if (state == null) return;
            if (state.status == UiState.Status.SUCCESS && state.data != null) {
                allLoadedInventory = new ArrayList<>(state.data);
                if (activeTab == TAB_INVENTORY) renderFilteredInventory();
            } else if (state.message != null && activeTab == TAB_INVENTORY) {
                showStatus(state.message);
            }
        });

        viewModel.getMovementsState().observe(this, state -> {
            if (state != null && state.status == UiState.Status.SUCCESS && state.data != null) {
                showMovementsDialog(state.data);
            }
        });

        viewModel.getActionMessage().observe(this, this::showStatus);
    }

    private void bindAnalytics(AnalyticsDto dto) {
        binding.txtKpiPendingVal.setText(String.valueOf(dto.pendingOrders));
        long inProgress = dto.awaitingPaymentOrders + dto.processingOrders + dto.shippingOrders;
        binding.txtKpiProgressVal.setText(String.valueOf(inProgress));
        binding.txtKpiRevLabel.setText("Doanh thu " + chartDays + " ngày");
        binding.txtKpiRevVal.setText(DashboardChartRules.formatCompactVnd(dto.periodRevenue != null ? dto.periodRevenue : dto.revenue));
        binding.txtKpiLowStockVal.setText(String.valueOf(dto.lowStock + dto.outOfStock));

        List<AnalyticsBarChartView.BarEntry> barEntries = new ArrayList<>();
        if (dto.revenueSeries != null) {
            for (AnalyticsDto.RevenuePoint pt : dto.revenueSeries) {
                barEntries.add(new AnalyticsBarChartView.BarEntry(pt.label, pt.revenue));
            }
        }
        binding.chartSellerRevenue.setEntries(barEntries);

        List<StatusDonutChartView.Slice> slices = new ArrayList<>();
        if (dto.ordersByStatus != null && !dto.ordersByStatus.isEmpty()) {
            for (AnalyticsDto.StatusSlice sl : dto.ordersByStatus) {
                slices.add(new StatusDonutChartView.Slice(sl.label, sl.count, colorForOrderSlice(sl.key)));
            }
        } else {
            slices.add(new StatusDonutChartView.Slice("Chờ duyệt", dto.pendingOrders, R.color.eyestore_chart_amber));
            slices.add(new StatusDonutChartView.Slice("Chờ TT", dto.awaitingPaymentOrders, R.color.eyestore_chart_purple));
            slices.add(new StatusDonutChartView.Slice("Đóng gói", dto.processingOrders, R.color.eyestore_chart_blue));
            slices.add(new StatusDonutChartView.Slice("Đang giao", dto.shippingOrders, R.color.eyestore_chart_teal));
            slices.add(new StatusDonutChartView.Slice("Đã giao", dto.deliveredOrders, R.color.eyestore_chart_sage));
        }
        binding.chartSellerStatusDonut.setSlices(slices);

        renderTopProducts(dto.topProducts);
        renderLowStockAlerts(dto.lowStockProducts);
    }

    private void renderTopProducts(List<AnalyticsDto.TopProductStat> topProducts) {
        binding.containerSellerTopProducts.removeAllViews();
        if (topProducts == null || topProducts.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("Chưa có dữ liệu bán chạy.");
            empty.setTextColor(ContextCompat.getColor(this, R.color.eyestore_muted));
            empty.setTextSize(12f);
            binding.containerSellerTopProducts.addView(empty);
            return;
        }
        int limit = Math.min(4, topProducts.size());
        float density = getResources().getDisplayMetrics().density;
        int imgSize = Math.round(44 * density);
        for (int i = 0; i < limit; i++) {
            AnalyticsDto.TopProductStat p = topProducts.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, Math.round(6 * density), 0, Math.round(6 * density));

            ImageView img = new ImageView(this);
            LinearLayout.LayoutParams imgLp = new LinearLayout.LayoutParams(imgSize, imgSize);
            imgLp.setMarginEnd(Math.round(10 * density));
            img.setLayoutParams(imgLp);
            img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            img.setBackgroundColor(ContextCompat.getColor(this, R.color.eyestore_surface_alt));
            ImageResourceMapper.loadImageUrl(img, p.imageUrl, R.drawable.img_product_titanium_round);

            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams infoLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            info.setLayoutParams(infoLp);

            TextView title = new TextView(this);
            title.setText((i + 1) + ". " + p.name);
            title.setTextColor(ContextCompat.getColor(this, R.color.eyestore_obsidian));
            title.setTextSize(13f);
            title.setMaxLines(1);

            TextView sub = new TextView(this);
            sub.setText("Đã bán: " + p.soldQuantity + " • Tồn: " + p.availableQuantity);
            sub.setTextColor(ContextCompat.getColor(this, R.color.eyestore_muted));
            sub.setTextSize(11f);

            info.addView(title);
            info.addView(sub);

            TextView rev = new TextView(this);
            rev.setText(CurrencyUtils.formatVnd(p.revenue != null ? p.revenue : p.salePrice));
            rev.setTextColor(ContextCompat.getColor(this, R.color.eyestore_sage));
            rev.setTextSize(12f);
            rev.setTypeface(rev.getTypeface(), android.graphics.Typeface.BOLD);

            row.addView(img);
            row.addView(info);
            row.addView(rev);
            row.setOnClickListener(v -> {
                Intent editIntent = new Intent(this, SellerProductFormActivity.class);
                editIntent.putExtra(IntentKeys.EXTRA_PRODUCT_ID, p.id);
                startActivity(editIntent);
            });
            binding.containerSellerTopProducts.addView(row);
        }
    }

    private void renderLowStockAlerts(List<AnalyticsDto.LowStockItem> lowItems) {
        binding.containerSellerLowStock.removeAllViews();
        if (lowItems == null || lowItems.isEmpty()) {
            binding.cardSellerLowStockList.setVisibility(View.GONE);
            return;
        }
        binding.cardSellerLowStockList.setVisibility(View.VISIBLE);
        float density = getResources().getDisplayMetrics().density;
        int limit = Math.min(5, lowItems.size());
        for (int i = 0; i < limit; i++) {
            AnalyticsDto.LowStockItem item = lowItems.get(i);
            TextView tv = new TextView(this);
            tv.setText("• " + item.name + " [" + item.sku + "] — Còn " + item.availableQuantity + " sp");
            tv.setTextColor(ContextCompat.getColor(this,
                    item.availableQuantity <= 0 ? R.color.eyestore_danger : R.color.eyestore_amber));
            tv.setTextSize(12f);
            tv.setPadding(0, Math.round(4 * density), 0, Math.round(4 * density));
            tv.setOnClickListener(v -> binding.sellerBottomNavigation.setSelectedItemId(R.id.seller_nav_inventory));
            binding.containerSellerLowStock.addView(tv);
        }
    }

    private int colorForOrderSlice(String key) {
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

    private void switchTab(int tab) {
        activeTab = tab;
        binding.scrollSellerOverview.setVisibility(tab == TAB_OVERVIEW ? View.VISIBLE : View.GONE);
        binding.layoutSellerListPanel.setVisibility(
                (tab == TAB_ORDERS || tab == TAB_PRODUCTS || tab == TAB_INVENTORY) ? View.VISIBLE : View.GONE);
        binding.layoutSellerAccountPanel.setVisibility(tab == TAB_ACCOUNT ? View.VISIBLE : View.GONE);
        binding.btnSellerOrderFilterSheet.setVisibility(tab == TAB_ORDERS ? View.VISIBLE : View.GONE);

        if (tab == TAB_OVERVIEW) {
            binding.txtSellerTitle.setText("Tổng quan cửa hàng");
            binding.txtSellerStatus.setVisibility(View.GONE);
            viewModel.loadAnalytics(chartDays);
        } else if (tab == TAB_ORDERS) {
            binding.txtSellerTitle.setText("Quản lý đơn hàng");
            binding.edtSellerSearch.setHint("Tìm mã đơn, tên hoặc SĐT khách...");
            binding.recyclerSellerOrders.setAdapter(orderAdapter);
            viewModel.loadAllOrders();
        } else if (tab == TAB_PRODUCTS) {
            binding.txtSellerTitle.setText("Sản phẩm cửa hàng");
            binding.edtSellerSearch.setHint("Tìm tên sản phẩm, SKU, thương hiệu...");
            binding.recyclerSellerOrders.setAdapter(productAdapter);
            viewModel.loadSellerProducts();
        } else if (tab == TAB_INVENTORY) {
            binding.txtSellerTitle.setText("Quản lý tồn kho");
            binding.edtSellerSearch.setHint("Tìm mã sản phẩm...");
            binding.recyclerSellerOrders.setAdapter(inventoryAdapter);
            viewModel.loadInventory();
        } else {
            binding.txtSellerTitle.setText("Tài khoản Seller");
            SessionManager session = SessionManager.getInstance(this);
            String name = session.getFullName();
            String email = session.getEmail();
            binding.txtSellerProfileName.setText(name != null && !name.isBlank() ? name : "Nhân viên bán hàng");
            binding.txtSellerProfileEmail.setText(email != null ? email : "");
        }
    }

    private void renderActiveList() {
        if (activeTab == TAB_ORDERS) renderFilteredOrders();
        else if (activeTab == TAB_PRODUCTS) renderFilteredProducts();
        else if (activeTab == TAB_INVENTORY) renderFilteredInventory();
    }

    private void renderFilteredOrders() {
        List<OrderDto> byStatus = OrderFlowRules.filterOrders(allLoadedOrders, activeOrderFilter);
        String q = ProductSearchRules.normalizeText(searchQuery);
        List<OrderDto> filtered = new ArrayList<>();
        for (OrderDto o : byStatus) {
            if (q.isEmpty()) {
                filtered.add(o);
                continue;
            }
            String hay = ProductSearchRules.normalizeText(
                    (o.orderCode != null ? o.orderCode : "")
                            + " " + (o.shippingAddress != null ? o.shippingAddress.recipientName : "")
                            + " " + (o.shippingAddress != null ? o.shippingAddress.recipientPhone : "")
            );
            if (hay.contains(q)) filtered.add(o);
        }
        orderAdapter.submitList(filtered);
        showStatus("Hiển thị " + filtered.size() + "/" + allLoadedOrders.size() + " đơn hàng");
    }

    private void renderFilteredProducts() {
        List<ProductDto> filtered = ProductSearchRules.filterOffline(
                allLoadedProducts, searchQuery, null, null, null, null, null,
                null, null, false, false, "newest"
        );
        productAdapter.submitList(filtered);
        showStatus("Sản phẩm đang quản lý: " + filtered.size() + "/" + allLoadedProducts.size());
    }

    private void renderFilteredInventory() {
        String q = searchQuery.toLowerCase(Locale.ROOT);
        List<Map<String, Object>> filtered = new ArrayList<>();
        for (Map<String, Object> row : allLoadedInventory) {
            String pid = row.get("productId") != null ? String.valueOf(row.get("productId")) : "";
            if (q.isEmpty() || pid.toLowerCase(Locale.ROOT).contains(q)) {
                filtered.add(row);
            }
        }
        inventoryAdapter.submitList(filtered);
        showStatus("Danh sách tồn kho: " + filtered.size() + " SKU");
    }

    private void showOrderStatusFilterDialog() {
        final String[] labels = {
                "Tất cả đơn",
                "Chờ duyệt",
                "Chờ thanh toán",
                "Đang xử lý / giao",
                "Đang đóng gói",
                "Đang giao",
                "Đã giao",
                "Đã từ chối / Hủy"
        };
        final String[] keys = {
                "ALL",
                "PENDING_APPROVAL",
                "APPROVED_AWAITING_PAYMENT",
                "IN_PROGRESS",
                "PROCESSING",
                "SHIPPING",
                "DELIVERED",
                "CLOSED"
        };
        new AlertDialog.Builder(this)
                .setTitle("Lọc đơn hàng theo trạng thái")
                .setItems(labels, (d, idx) -> {
                    activeOrderFilter = keys[idx];
                    binding.btnSellerOrderFilterSheet.setText("Trạng thái: " + labels[idx] + " ▼");
                    renderFilteredOrders();
                })
                .show();
    }

    private void refreshActiveTab() {
        if (activeTab == TAB_OVERVIEW) viewModel.loadAnalytics(chartDays);
        else if (activeTab == TAB_ORDERS) viewModel.loadAllOrders();
        else if (activeTab == TAB_PRODUCTS) viewModel.loadSellerProducts();
        else if (activeTab == TAB_INVENTORY) viewModel.loadInventory();
    }

    private void showStatus(String msg) {
        if (msg == null || msg.isBlank()) {
            binding.txtSellerStatus.setVisibility(View.GONE);
        } else {
            binding.txtSellerStatus.setText(msg);
            binding.txtSellerStatus.setVisibility(View.VISIBLE);
        }
    }

    private void logoutSeller() {
        new AuthRepository(this).logout();
        RoleNavigator.navigateHome(this);
        finish();
    }

    private void showMovementsDialog(List<Map<String, Object>> movements) {
        StringBuilder sb = new StringBuilder();
        int limit = Math.min(20, movements.size());
        for (int i = 0; i < limit; i++) {
            Map<String, Object> mv = movements.get(i);
            sb.append("• ").append(mv.get("productId"))
                    .append(" [").append(mv.get("movementType")).append("] ")
                    .append("Δ ").append(mv.get("quantityDelta"))
                    .append(" (").append(mv.get("stockBefore")).append(" -> ").append(mv.get("stockAfter")).append(")")
                    .append("\n  ").append(mv.get("reason")).append("\n\n");
        }
        new AlertDialog.Builder(this)
                .setTitle("Lịch sử biến động kho gần nhất")
                .setMessage(sb.length() > 0 ? sb.toString().trim() : "Chưa có biến động kho.")
                .setPositiveButton("Đóng", null)
                .show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (viewModel != null) {
            viewModel.loadAnalytics(chartDays);
            refreshActiveTab();
        }
    }
}
