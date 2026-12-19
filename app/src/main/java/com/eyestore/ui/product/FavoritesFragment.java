package com.eyestore.ui.product;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import com.eyestore.core.constants.IntentKeys;
import com.eyestore.data.model.ProductDto;
import com.eyestore.data.repository.CompareRepository;
import com.eyestore.data.repository.FavoriteRepository;
import com.eyestore.data.repository.RepoCallback;
import com.eyestore.databinding.FragmentFavoritesBinding;
import com.eyestore.ui.home.ProductAdapter;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class FavoritesFragment extends Fragment {
    private FragmentFavoritesBinding binding;
    private FavoriteRepository favoriteRepository;
    private CompareRepository compareRepository;
    private ProductAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentFavoritesBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        favoriteRepository = new FavoriteRepository(requireContext());
        compareRepository = new CompareRepository(requireContext());

        adapter = new ProductAdapter(product -> {
            Intent i = new Intent(requireContext(), ProductDetailActivity.class);
            i.putExtra(IntentKeys.EXTRA_PRODUCT_ID, product.id);
            startActivity(i);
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
                                    Boolean.TRUE.equals(added) ? "Đã lưu yêu thích." : "Đã bỏ khỏi yêu thích.",
                                    Toast.LENGTH_SHORT).show();
                            loadFavorites();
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
                        requireContext(), compareRepository, product, FavoritesFragment.this::refreshCompareIds);
            }
        });

        int cols = getResources().getConfiguration().screenWidthDp < 360 ? 1 : 2;
        binding.recyclerFavorites.setLayoutManager(new GridLayoutManager(requireContext(), cols));
        binding.recyclerFavorites.setAdapter(adapter);

        binding.btnFavoritesCompare.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), CompareActivity.class)));
    }

    @Override
    public void onResume() {
        super.onResume();
        loadFavorites();
        refreshCompareIds();
    }

    private void loadFavorites() {
        if (binding == null) return;
        binding.progressFavorites.setVisibility(View.VISIBLE);
        favoriteRepository.getFavorites(new RepoCallback<>() {
            @Override
            public void onSuccess(List<ProductDto> data) {
                if (!isAdded() || binding == null) return;
                requireActivity().runOnUiThread(() -> {
                    binding.progressFavorites.setVisibility(View.GONE);
                    if (data == null || data.isEmpty()) {
                        adapter.submitList(null);
                        binding.txtFavoritesEmpty.setVisibility(View.VISIBLE);
                    } else {
                        binding.txtFavoritesEmpty.setVisibility(View.GONE);
                        Set<String> favIds = new HashSet<>();
                        for (ProductDto p : data) favIds.add(p.id);
                        adapter.setFavoriteIds(favIds);
                        adapter.submitList(data);
                    }
                });
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {
                if (!isAdded() || binding == null) return;
                requireActivity().runOnUiThread(() -> {
                    binding.progressFavorites.setVisibility(View.GONE);
                    binding.txtFavoritesEmpty.setText(message);
                    binding.txtFavoritesEmpty.setVisibility(View.VISIBLE);
                });
            }
        });
    }

    private void refreshCompareIds() {
        compareRepository.getCompareIds(new RepoCallback<>() {
            @Override
            public void onSuccess(Set<String> ids) {
                if (!isAdded() || binding == null) return;
                requireActivity().runOnUiThread(() -> {
                    adapter.setCompareIds(ids);
                    binding.btnFavoritesCompare.setText("So sánh (" + ids.size() + "/3)");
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
