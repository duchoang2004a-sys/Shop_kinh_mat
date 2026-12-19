package com.eyestore.ui.orders;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.eyestore.core.constants.IntentKeys;
import com.eyestore.core.network.SessionManager;
import com.eyestore.data.model.OrderDto;
import com.eyestore.databinding.FragmentOrderHistoryBinding;
import com.eyestore.domain.rules.OrderFlowRules;
import com.eyestore.ui.common.UiState;
import com.eyestore.ui.profile.PaymentHistoryActivity;

import java.util.ArrayList;
import java.util.List;

public class OrderHistoryFragment extends Fragment {
    private static final String[] FILTER_KEYS = {
            "ALL", "PENDING_APPROVAL", "APPROVED_ALL", "APPROVED_AWAITING_PAYMENT",
            "PAID_ONLY", "PROCESSING", "SHIPPING", "DELIVERED", "REJECTED", "CANCELLED"
    };
    private static final String[] FILTER_LABELS = {
            "Tất cả đơn hàng", "Chờ duyệt", "Đã duyệt", "Chờ thanh toán",
            "Đã thanh toán", "Đang chuẩn bị", "Đang giao", "Đã giao", "Đã từ chối", "Đã hủy"
    };

    private FragmentOrderHistoryBinding binding;
    private OrdersViewModel viewModel;
    private OrderAdapter adapter;
    private List<OrderDto> cachedOrders = new ArrayList<>();
    private String activeFilter = "ALL";
    private String activeFilterLabel = "Tất cả đơn hàng";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentOrderHistoryBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(OrdersViewModel.class);

        adapter = new OrderAdapter(order -> {
            Intent i = new Intent(requireContext(), OrderTrackingActivity.class);
            i.putExtra(IntentKeys.EXTRA_ORDER_ID, order.id);
            startActivity(i);
        });
        binding.recyclerOrders.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerOrders.setAdapter(adapter);

        binding.btnRefreshOrders.setOnClickListener(v -> {
            if (SessionManager.getInstance(requireContext()).isLoggedIn()) {
                viewModel.loadMyOrders();
            }
        });

        binding.btnOpenPaymentHistory.setOnClickListener(v -> {
            if (SessionManager.getInstance(requireContext()).isLoggedIn()) {
                startActivity(new Intent(requireContext(), PaymentHistoryActivity.class));
            }
        });

        binding.btnFilterOrdersSheet.setOnClickListener(v -> showFilterDialog());

        viewModel.getOrdersState().observe(getViewLifecycleOwner(), state -> {
            if (state == null || binding == null) return;
            binding.progressOrders.setVisibility(state.status == UiState.Status.LOADING ? View.VISIBLE : View.GONE);

            if (state.status == UiState.Status.LOADING) {
                return;
            }
            if (state.status == UiState.Status.SUCCESS && state.data != null) {
                cachedOrders = new ArrayList<>(state.data);
                binding.txtOrdersSyncWarning.setVisibility(View.GONE);
                renderFilteredList();
            } else if (state.status == UiState.Status.EMPTY) {
                cachedOrders.clear();
                binding.txtOrdersSyncWarning.setVisibility(View.GONE);
                adapter.submitList(null);
                binding.txtOrdersEmpty.setText(state.message != null ? state.message : "Bạn chưa có đơn hàng nào.");
                binding.txtOrdersEmpty.setVisibility(View.VISIBLE);
            } else {
                if (!cachedOrders.isEmpty()) {
                    binding.txtOrdersSyncWarning.setText(
                            "Không thể đồng bộ mới (" + (state.message != null ? state.message : "Lỗi mạng")
                                    + "). Đang hiển thị dữ liệu gần nhất."
                    );
                    binding.txtOrdersSyncWarning.setVisibility(View.VISIBLE);
                    renderFilteredList();
                } else {
                    adapter.submitList(null);
                    binding.txtOrdersSyncWarning.setVisibility(View.GONE);
                    binding.txtOrdersEmpty.setText(state.message != null ? state.message : "Không thể tải danh sách đơn hàng.");
                    binding.txtOrdersEmpty.setVisibility(View.VISIBLE);
                }
            }
        });
    }

    private void showFilterDialog() {
        new AlertDialog.Builder(requireContext())
                .setTitle("Lọc trạng thái đơn hàng")
                .setItems(FILTER_LABELS, (dialog, which) -> {
                    activeFilter = FILTER_KEYS[which];
                    activeFilterLabel = FILTER_LABELS[which];
                    if (binding != null) {
                        binding.btnFilterOrdersSheet.setText("Lọc trạng thái: " + activeFilterLabel + " ▼");
                    }
                    renderFilteredList();
                })
                .show();
    }

    private void renderFilteredList() {
        List<OrderDto> filtered = OrderFlowRules.filterOrders(cachedOrders, activeFilter);
        adapter.submitList(filtered);
        if (filtered.isEmpty()) {
            binding.txtOrdersEmpty.setText("Không có đơn hàng nào thuộc nhóm trạng thái này.");
            binding.txtOrdersEmpty.setVisibility(View.VISIBLE);
        } else {
            binding.txtOrdersEmpty.setVisibility(View.GONE);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (SessionManager.getInstance(requireContext()).isLoggedIn()) {
            viewModel.loadMyOrders();
        } else {
            cachedOrders.clear();
            adapter.submitList(null);
            binding.txtOrdersSyncWarning.setVisibility(View.GONE);
            binding.txtOrdersEmpty.setText("Đăng nhập để xem lịch sử đơn hàng của bạn.");
            binding.txtOrdersEmpty.setVisibility(View.VISIBLE);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
