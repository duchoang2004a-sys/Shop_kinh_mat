package com.eyestore.ui.home;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.GridLayoutManager;
import com.eyestore.R;
import com.eyestore.core.constants.IntentKeys;
import com.eyestore.core.network.SessionManager;
import com.eyestore.data.model.ProductDto;
import com.eyestore.data.repository.CompareRepository;
import com.eyestore.data.repository.FavoriteRepository;
import com.eyestore.data.repository.RecentlyViewedManager;
import com.eyestore.data.repository.RepoCallback;
import com.eyestore.databinding.FragmentHomeBinding;
import com.eyestore.ui.MainActivity;
import com.eyestore.ui.common.UiState;
import com.eyestore.ui.product.CategoryGridBottomSheet;
import com.eyestore.ui.product.CompareActivity;
import com.eyestore.ui.product.CompareDialogHelper;
import com.eyestore.ui.product.ProductDetailActivity;
import com.eyestore.ui.profile.NotificationsActivity;

import java.util.List;
import java.util.Set;

public class HomeFragment extends Fragment {
    private FragmentHomeBinding binding;
    private HomeViewModel viewModel;
    private ProductAdapter adapter;
    private ProductAdapter recentAdapter;
    private FavoriteRepository favoriteRepository;
    private CompareRepository compareRepository;
    private RecentlyViewedManager recentlyViewedManager;

    private String activeSort = "bestseller";
    private Boolean activeDeepDiscount = null;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentHomeBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(HomeViewModel.class);
        favoriteRepository = new FavoriteRepository(requireContext());
        compareRepository = new CompareRepository(requireContext());
        recentlyViewedManager = new RecentlyViewedManager(requireContext());

        int cols = getResources().getConfiguration().screenWidthDp < 360 ? 1 : 2;
        adapter = createProductAdapter();
        recentAdapter = createProductAdapter();

        binding.recyclerHomeProducts.setLayoutManager(new GridLayoutManager(requireContext(), cols));
        binding.recyclerHomeProducts.setAdapter(adapter);
        binding.recyclerRecentlyViewed.setLayoutManager(new GridLayoutManager(requireContext(), cols));
        binding.recyclerRecentlyViewed.setAdapter(recentAdapter);

        binding.btnHomeSearchBar.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity main) {
                main.openCatalogWithSearch("");
            }
        });

        binding.btnHomeCategories.setOnClickListener(v -> {
            CategoryGridBottomSheet sheet = new CategoryGridBottomSheet();
            sheet.setListener((categoryId, categoryName) -> {
                if (getActivity() instanceof MainActivity main) {
                    main.openCatalogWithCategory(categoryId, categoryName);
                }
            });
            sheet.show(getParentFragmentManager(), "category_grid");
        });

        binding.btnHomeNotifications.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), NotificationsActivity.class)));

        binding.btnHomeCompare.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), CompareActivity.class)));

        binding.btnOpenConsult.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity main) {
                main.navigateToTab(R.id.consultationFragment);
            }
        });

        binding.btnTabBestseller.setOnClickListener(v -> switchHomeTab("bestseller", null));
        binding.btnTabNewest.setOnClickListener(v -> switchHomeTab("newest", null));
        binding.btnDeepDiscount.setOnClickListener(v -> switchHomeTab("deep_discount_today", Boolean.TRUE));

        viewModel.getProductsState().observe(getViewLifecycleOwner(), state -> {
            if (state == null || binding == null) return;
            binding.progressHome.setVisibility(state.status == UiState.Status.LOADING ? View.VISIBLE : View.GONE);
            binding.txtHomeError.setVisibility(
                    (state.status == UiState.Status.ERROR || state.status == UiState.Status.OFFLINE
                            || state.status == UiState.Status.EMPTY)
                            ? View.VISIBLE : View.GONE);
            if (state.status == UiState.Status.SUCCESS) {
                adapter.submitList(state.data);
            } else {
                adapter.submitList(null);
                if (state.message != null) binding.txtHomeError.setText(state.message);
            }
        });

        viewModel.getUnreadNotifCount().observe(getViewLifecycleOwner(), count -> {
            if (binding == null) return;
            long c = count != null ? count : 0L;
            if (c > 0) {
                binding.txtHomeNotifBadge.setText(c > 9 ? "9+" : String.valueOf(c));
                binding.txtHomeNotifBadge.setVisibility(View.VISIBLE);
            } else {
                binding.txtHomeNotifBadge.setVisibility(View.GONE);
            }
        });

        switchHomeTab("bestseller", null);
    }

    private ProductAdapter createProductAdapter() {
        ProductAdapter pAdapter = new ProductAdapter(product -> {
            Intent intent = new Intent(requireContext(), ProductDetailActivity.class);
            intent.putExtra(IntentKeys.EXTRA_PRODUCT_ID, product.id);
            startActivity(intent);
        });
        pAdapter.setActionListener(new ProductAdapter.OnProductActionListener() {
            @Override
            public void onToggleFavorite(ProductDto product, boolean currentlyFavorite) {
                favoriteRepository.toggleFavorite(product, currentlyFavorite, new RepoCallback<>() {
                    @Override
                    public void onSuccess(Boolean added) {
                        if (!isAdded()) return;
                        requireActivity().runOnUiThread(() -> {
                            Toast.makeText(requireContext(),
                                    Boolean.TRUE.equals(added) ? "Đã lưu yêu thích." : "Đã bỏ yêu thích.",
                                    Toast.LENGTH_SHORT).show();
                            refreshBadges();
                        });
                    }
                    @Override
                    public void onError(String c, String m, boolean o) {
                        if (!isAdded()) return;
                        requireActivity().runOnUiThread(() ->
                                Toast.makeText(requireContext(), m, Toast.LENGTH_SHORT).show());
                    }
                });
            }

            @Override
            public void onToggleCompare(ProductDto product) {
                CompareDialogHelper.handleAddOrToggleCompare(
                        requireContext(), compareRepository, product, HomeFragment.this::refreshBadges);
            }
        });
        return pAdapter;
    }

    private void switchHomeTab(String sortMode, Boolean deepDiscount) {
        this.activeSort = sortMode;
        this.activeDeepDiscount = deepDiscount;
        binding.btnTabBestseller.setAlpha("bestseller".equals(sortMode) ? 1.0f : 0.65f);
        binding.btnTabNewest.setAlpha("newest".equals(sortMode) ? 1.0f : 0.65f);
        binding.btnDeepDiscount.setAlpha(Boolean.TRUE.equals(deepDiscount) ? 1.0f : 0.65f);
        viewModel.loadHomeSection(activeSort, activeDeepDiscount);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (viewModel != null) {
            viewModel.loadHomeSection(activeSort, activeDeepDiscount);
            if (SessionManager.getInstance(requireContext()).isLoggedIn()) {
                viewModel.loadUnreadNotificationCount();
            } else if (binding != null) {
                binding.txtHomeNotifBadge.setVisibility(View.GONE);
            }
        }
        refreshRecentlyViewed();
        refreshBadges();
    }

    private void refreshRecentlyViewed() {
        if (binding == null || recentlyViewedManager == null) return;
        List<ProductDto> recent = recentlyViewedManager.getRecentProducts();
        if (recent.isEmpty()) {
            binding.sectionRecentlyViewed.setVisibility(View.GONE);
        } else {
            binding.sectionRecentlyViewed.setVisibility(View.VISIBLE);
            recentAdapter.submitList(recent.size() > 4 ? recent.subList(0, 4) : recent);
        }
    }

    private void refreshBadges() {
        favoriteRepository.getFavoriteIds(new RepoCallback<>() {
            @Override
            public void onSuccess(Set<String> ids) {
                if (!isAdded() || binding == null) return;
                requireActivity().runOnUiThread(() -> {
                    adapter.setFavoriteIds(ids);
                    recentAdapter.setFavoriteIds(ids);
                });
            }
            @Override public void onError(String c, String m, boolean o) {}
        });
        compareRepository.getCompareIds(new RepoCallback<>() {
            @Override
            public void onSuccess(Set<String> ids) {
                if (!isAdded() || binding == null) return;
                requireActivity().runOnUiThread(() -> {
                    adapter.setCompareIds(ids);
                    recentAdapter.setCompareIds(ids);
                    binding.btnHomeCompare.setText("So sánh (" + ids.size() + "/3)");
                });
            }
            @Override public void onError(String c, String m, boolean o) {}
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
