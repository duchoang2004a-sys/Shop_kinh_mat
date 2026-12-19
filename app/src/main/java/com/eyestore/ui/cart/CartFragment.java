package com.eyestore.ui.cart;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.eyestore.core.network.SessionManager;
import com.eyestore.core.utils.CurrencyUtils;
import com.eyestore.databinding.FragmentCartBinding;
import com.eyestore.domain.usecase.CheckGuestPurchaseAccessUseCase;
import com.eyestore.ui.checkout.CheckoutActivity;
import com.eyestore.ui.common.UiState;
import com.eyestore.ui.guest.GuestLoginPromptDialog;

public class CartFragment extends Fragment {
    private FragmentCartBinding binding;
    private CartViewModel viewModel;
    private CartAdapter adapter;
    private final CheckGuestPurchaseAccessUseCase accessUseCase = new CheckGuestPurchaseAccessUseCase();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentCartBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(CartViewModel.class);

        adapter = new CartAdapter(new CartAdapter.CartActionListener() {
            @Override
            public void onQuantityChange(com.eyestore.data.model.CartItemDto item, int newQty) {
                viewModel.updateQuantity(item.id, newQty);
            }

            @Override
            public void onRemove(com.eyestore.data.model.CartItemDto item) {
                viewModel.removeItem(item.id);
            }
        });

        binding.recyclerCartItems.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerCartItems.setAdapter(adapter);

        binding.btnCheckoutCart.setOnClickListener(v -> {
            SessionManager session = SessionManager.getInstance(requireContext());
            if (!accessUseCase.checkAccess(session.isLoggedIn(), session.getPrimaryRole()).allowed) {
                GuestLoginPromptDialog.newInstance("", 1, "CHECKOUT", "Standard")
                        .show(getParentFragmentManager(), "guest_prompt_cart");
                return;
            }
            startActivity(new Intent(requireContext(), CheckoutActivity.class));
        });

        viewModel.getCartState().observe(getViewLifecycleOwner(), state -> {
            if (state == null) return;
            if (state.status == UiState.Status.SUCCESS && state.data != null) {
                binding.txtCartEmpty.setVisibility(View.GONE);
                adapter.submitList(state.data.items);
                binding.txtCartSubtotal.setText("Tạm tính: " + CurrencyUtils.formatVnd(state.data.subtotal));
                binding.btnCheckoutCart.setEnabled(true);
            } else {
                adapter.submitList(null);
                binding.txtCartEmpty.setText(state.message != null ? state.message : "Giỏ hàng trống.");
                binding.txtCartEmpty.setVisibility(View.VISIBLE);
                binding.txtCartSubtotal.setText("Tạm tính: 0 đ");
                binding.btnCheckoutCart.setEnabled(false);
            }
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        SessionManager session = SessionManager.getInstance(requireContext());
        if (!session.isLoggedIn()) {
            binding.txtCartEmpty.setText(CheckGuestPurchaseAccessUseCase.GUEST_PROMPT_MESSAGE);
            binding.txtCartEmpty.setVisibility(View.VISIBLE);
            binding.btnCheckoutCart.setEnabled(false);
        } else {
            viewModel.loadCart();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
