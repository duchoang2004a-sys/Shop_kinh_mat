package com.eyestore.ui.product;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.GridLayoutManager;
import com.eyestore.R;
import com.eyestore.core.constants.IntentKeys;
import com.eyestore.data.model.ProductDto;
import com.eyestore.data.repository.CompareRepository;
import com.eyestore.data.repository.FavoriteRepository;
import com.eyestore.data.repository.RepoCallback;
import com.eyestore.data.repository.SearchHistoryManager;
import com.eyestore.databinding.FragmentProductListBinding;
import com.eyestore.ui.MainActivity;
import com.eyestore.ui.common.UiState;
import com.eyestore.ui.home.ProductAdapter;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class ProductListFragment extends Fragment {
    private FragmentProductListBinding binding;
    private ProductViewModel viewModel;
    private ProductAdapter adapter;
    private FavoriteRepository favoriteRepository;
    private CompareRepository compareRepository;
    private SearchHistoryManager historyManager;

    private final Handler debounceHandler = new Handler(Looper.getMainLooper());
    private Runnable pendingSearchTask;
    private boolean suppressWatcher = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentProductListBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(ProductViewModel.class);
        favoriteRepository = new FavoriteRepository(requireContext());
        compareRepository = new CompareRepository(requireContext());
        historyManager = new SearchHistoryManager(requireContext());

        adapter = new ProductAdapter(product -> {
            Intent intent = new Intent(requireContext(), ProductDetailActivity.class);
            intent.putExtra(IntentKeys.EXTRA_PRODUCT_ID, product.id);
            startActivity(intent);
        });
        adapter.setActionListener(new ProductAdapter.OnProductActionListener() {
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
                        requireContext(), compareRepository, product, ProductListFragment.this::refreshBadges);
            }
        });

        int cols = getResources().getConfiguration().screenWidthDp < 360 ? 1 : 2;
        binding.recyclerCatalogProducts.setLayoutManager(new GridLayoutManager(requireContext(), cols));
        binding.recyclerCatalogProducts.setAdapter(adapter);

        setupSearchBar();

        binding.btnOpenCategories.setOnClickListener(v -> {
            CategoryGridBottomSheet sheet = new CategoryGridBottomSheet();
            sheet.setListener((categoryId, categoryName) -> {
                viewModel.currentCategoryId = categoryId;
                viewModel.currentCategoryName = categoryId != null ? categoryName : null;
                updateActiveFilterBar();
                viewModel.loadCatalog();
            });
            sheet.show(getParentFragmentManager(), "category_grid_catalog");
        });

        binding.btnOpenFilter.setOnClickListener(v -> {
            ProductFilterBottomSheet sheet = new ProductFilterBottomSheet();
            sheet.setFilterListener((brandId, brandName, material, frameStyle, color,
                                     minPrice, maxPrice, inStockOnly, onSaleOnly, sortMode) -> {
                viewModel.currentQuery = binding.edtSearchProducts.getText().toString().trim();
                viewModel.currentBrandId = brandId;
                viewModel.currentBrandName = brandName;
                viewModel.currentMaterial = material;
                viewModel.currentFrameStyle = frameStyle;
                viewModel.currentColor = color;
                viewModel.currentMinPrice = minPrice;
                viewModel.currentMaxPrice = maxPrice;
                viewModel.currentInStockOnly = inStockOnly ? Boolean.TRUE : null;
                viewModel.currentOnSaleOnly = onSaleOnly ? Boolean.TRUE : null;
                viewModel.currentSort = sortMode;
                updateActiveFilterBar();
                viewModel.loadCatalog();
            });
            sheet.show(getParentFragmentManager(), "filter_sheet");
        });

        binding.btnClearAllFilters.setOnClickListener(v -> {
            suppressWatcher = true;
            binding.edtSearchProducts.setText("");
            suppressWatcher = false;
            binding.btnClearSearch.setVisibility(View.GONE);
            binding.panelSearchSuggestions.setVisibility(View.GONE);
            viewModel.resetFilters();
            updateActiveFilterBar();
            viewModel.loadCatalog();
        });

        binding.btnCatalogCompare.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), CompareActivity.class)));

        binding.btnCatalogRetry.setOnClickListener(v -> viewModel.loadCatalog());
        binding.btnLoadMoreProducts.setOnClickListener(v -> viewModel.loadNextPage());

        viewModel.getCatalogState().observe(getViewLifecycleOwner(), state -> {
            if (state == null || binding == null) return;
            binding.progressCatalog.setVisibility(state.status == UiState.Status.LOADING ? View.VISIBLE : View.GONE);
            boolean showEmptyOrErr = state.status == UiState.Status.EMPTY
                    || state.status == UiState.Status.ERROR || state.status == UiState.Status.OFFLINE;
            binding.layoutCatalogState.setVisibility(showEmptyOrErr ? View.VISIBLE : View.GONE);
            if (state.status == UiState.Status.SUCCESS) {
                adapter.submitList(state.data);
            } else {
                adapter.submitList(null);
                if (state.message != null) binding.txtCatalogState.setText(state.message);
            }
        });

        viewModel.getHasMorePages().observe(getViewLifecycleOwner(), hasMore -> {
            if (binding != null) {
                binding.btnLoadMoreProducts.setVisibility(Boolean.TRUE.equals(hasMore) ? View.VISIBLE : View.GONE);
            }
        });

        viewModel.getSuggestions().observe(getViewLifecycleOwner(), list -> {
            if (binding == null) return;
            String current = binding.edtSearchProducts.getText().toString().trim();
            if (binding.edtSearchProducts.hasFocus() && !current.isEmpty()) {
                renderSuggestionItems(list, false);
            }
        });

        consumeMainNavArgs();
        updateActiveFilterBar();
        viewModel.loadCatalog();
    }

    private void setupSearchBar() {
        binding.edtSearchProducts.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus && binding != null) {
                String q = binding.edtSearchProducts.getText().toString().trim();
                if (q.isEmpty()) {
                    renderSuggestionItems(historyManager.getHistory(), true);
                } else {
                    viewModel.fetchSuggestions(q);
                }
            } else if (binding != null) {
                binding.panelSearchSuggestions.setVisibility(View.GONE);
            }
        });

        binding.edtSearchProducts.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                if (suppressWatcher || binding == null) return;
                String q = s != null ? s.toString().trim() : "";
                binding.btnClearSearch.setVisibility(q.isEmpty() ? View.GONE : View.VISIBLE);

                if (pendingSearchTask != null) debounceHandler.removeCallbacks(pendingSearchTask);
                pendingSearchTask = () -> {
                    viewModel.currentQuery = q;
                    viewModel.loadCatalog();
                    if (q.isEmpty()) {
                        renderSuggestionItems(historyManager.getHistory(), true);
                    } else {
                        viewModel.fetchSuggestions(q);
                    }
                };
                debounceHandler.postDelayed(pendingSearchTask, 350);
            }
        });

        binding.edtSearchProducts.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                if (pendingSearchTask != null) debounceHandler.removeCallbacks(pendingSearchTask);
                String q = v.getText().toString().trim();
                historyManager.recordQuery(q);
                viewModel.currentQuery = q;
                binding.panelSearchSuggestions.setVisibility(View.GONE);
                viewModel.loadCatalog();
                return true;
            }
            return false;
        });

        binding.btnClearSearch.setOnClickListener(v -> {
            if (pendingSearchTask != null) debounceHandler.removeCallbacks(pendingSearchTask);
            suppressWatcher = true;
            binding.edtSearchProducts.setText("");
            suppressWatcher = false;
            binding.btnClearSearch.setVisibility(View.GONE);
            viewModel.currentQuery = null;
            renderSuggestionItems(historyManager.getHistory(), true);
            viewModel.loadCatalog();
        });

        binding.btnClearSearchHistory.setOnClickListener(v -> {
            historyManager.clearHistory();
            binding.panelSearchSuggestions.setVisibility(View.GONE);
        });
    }

    private void renderSuggestionItems(List<String> list, boolean isHistory) {
        if (binding == null) return;
        binding.containerSuggestions.removeAllViews();
        if (list == null || list.isEmpty()) {
            binding.panelSearchSuggestions.setVisibility(View.GONE);
            return;
        }
        binding.txtSuggestionHeader.setText(isHistory ? "Tìm kiếm gần đây" : "Gợi ý sản phẩm / thương hiệu");
        binding.btnClearSearchHistory.setVisibility(isHistory ? View.VISIBLE : View.GONE);
        binding.panelSearchSuggestions.setVisibility(View.VISIBLE);

        for (String item : list) {
            TextView tv = new TextView(requireContext());
            tv.setText((isHistory ? "🕒  " : "🔍  ") + item);
            tv.setTextColor(ContextCompat.getColor(requireContext(), R.color.eyestore_obsidian));
            tv.setTextSize(13f);
            tv.setPadding(8, 12, 8, 12);
            tv.setOnClickListener(v -> {
                suppressWatcher = true;
                binding.edtSearchProducts.setText(item);
                binding.edtSearchProducts.setSelection(item.length());
                suppressWatcher = false;
                binding.btnClearSearch.setVisibility(View.VISIBLE);
                binding.panelSearchSuggestions.setVisibility(View.GONE);
                historyManager.recordQuery(item);
                viewModel.currentQuery = item;
                viewModel.loadCatalog();
            });
            binding.containerSuggestions.addView(tv);
        }
    }

    private void consumeMainNavArgs() {
        if (getActivity() instanceof MainActivity main) {
            String catId = main.consumePendingCategoryId();
            String catName = main.consumePendingCategoryName();
            String q = main.consumePendingQuery();
            if (catId != null || catName != null) {
                viewModel.currentCategoryId = catId;
                viewModel.currentCategoryName = catId != null ? catName : null;
            }
            if (q != null) {
                suppressWatcher = true;
                binding.edtSearchProducts.setText(q);
                suppressWatcher = false;
                viewModel.currentQuery = q;
                binding.btnClearSearch.setVisibility(q.isEmpty() ? View.GONE : View.VISIBLE);
                if (q.isEmpty()) {
                    binding.edtSearchProducts.requestFocus();
                }
            }
        }
    }

    private void updateActiveFilterBar() {
        if (binding == null) return;
        List<String> parts = new ArrayList<>();
        if (viewModel.currentCategoryName != null) parts.add("DM: " + viewModel.currentCategoryName);
        if (viewModel.currentBrandName != null) parts.add("Hãng: " + viewModel.currentBrandName);
        if (viewModel.currentMaterial != null) parts.add(viewModel.currentMaterial);
        if (viewModel.currentFrameStyle != null) parts.add(viewModel.currentFrameStyle);
        if (viewModel.currentColor != null) parts.add(viewModel.currentColor);
        if (viewModel.currentMaxPrice != null) parts.add("≤ " + viewModel.currentMaxPrice.toPlainString() + "đ");
        if (Boolean.TRUE.equals(viewModel.currentInStockOnly)) parts.add("Còn hàng");
        if (Boolean.TRUE.equals(viewModel.currentOnSaleOnly)) parts.add("Đang giảm");

        if (parts.isEmpty() && ("featured".equals(viewModel.currentSort) || viewModel.currentSort == null)) {
            binding.layoutActiveFilterBar.setVisibility(View.GONE);
        } else {
            if (parts.isEmpty()) parts.add("Sắp xếp: " + viewModel.currentSort);
            binding.txtActiveFilterSummary.setText(String.join(" • ", parts));
            binding.layoutActiveFilterBar.setVisibility(View.VISIBLE);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        consumeMainNavArgs();
        updateActiveFilterBar();
        if (viewModel != null) {
            viewModel.loadCatalog();
        }
        refreshBadges();
    }

    private void refreshBadges() {
        favoriteRepository.getFavoriteIds(new RepoCallback<>() {
            @Override
            public void onSuccess(Set<String> ids) {
                if (!isAdded() || binding == null) return;
                requireActivity().runOnUiThread(() -> adapter.setFavoriteIds(ids));
            }
            @Override public void onError(String c, String m, boolean o) {}
        });
        compareRepository.getCompareIds(new RepoCallback<>() {
            @Override
            public void onSuccess(Set<String> ids) {
                if (!isAdded() || binding == null) return;
                requireActivity().runOnUiThread(() -> {
                    adapter.setCompareIds(ids);
                    binding.btnCatalogCompare.setText("SS (" + ids.size() + "/3)");
                });
            }
            @Override public void onError(String c, String m, boolean o) {}
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (pendingSearchTask != null) debounceHandler.removeCallbacks(pendingSearchTask);
        binding = null;
    }
}
