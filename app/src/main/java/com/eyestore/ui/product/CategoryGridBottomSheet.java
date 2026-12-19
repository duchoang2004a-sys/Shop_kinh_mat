package com.eyestore.ui.product;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.eyestore.data.model.CatalogMetadataDto;
import com.eyestore.data.repository.ProductRepository;
import com.eyestore.data.repository.RepoCallback;
import com.eyestore.databinding.BottomSheetCategoryGridBinding;
import com.eyestore.databinding.ItemCategoryGridBinding;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

import java.util.ArrayList;
import java.util.List;

public class CategoryGridBottomSheet extends BottomSheetDialogFragment {
    public interface OnCategorySelectedListener {
        void onCategorySelected(@Nullable String categoryId, @NonNull String categoryName);
    }

    private BottomSheetCategoryGridBinding binding;
    private OnCategorySelectedListener listener;

    public void setListener(OnCategorySelectedListener listener) {
        this.listener = listener;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = BottomSheetCategoryGridBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        CategoryAdapter adapter = new CategoryAdapter(item -> {
            if (listener != null) {
                listener.onCategorySelected(item.id, item.name);
            }
            dismiss();
        });
        binding.recyclerCategoryGrid.setLayoutManager(new GridLayoutManager(requireContext(), 2));
        binding.recyclerCategoryGrid.setAdapter(adapter);

        binding.btnCategoryAll.setOnClickListener(v -> {
            if (listener != null) {
                listener.onCategorySelected(null, "Tất cả danh mục");
            }
            dismiss();
        });

        adapter.submitList(defaultCategories());
        binding.progressCategories.setVisibility(View.VISIBLE);
        new ProductRepository(requireContext()).getCatalogMetadata(new RepoCallback<>() {
            @Override
            public void onSuccess(CatalogMetadataDto data) {
                if (!isAdded() || binding == null) return;
                requireActivity().runOnUiThread(() -> {
                    binding.progressCategories.setVisibility(View.GONE);
                    if (data != null && data.categories != null && !data.categories.isEmpty()) {
                        adapter.submitList(data.categories);
                    }
                });
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {
                if (!isAdded() || binding == null) return;
                requireActivity().runOnUiThread(() -> binding.progressCategories.setVisibility(View.GONE));
            }
        });
    }

    private List<CatalogMetadataDto.CategoryItem> defaultCategories() {
        List<CatalogMetadataDto.CategoryItem> list = new ArrayList<>();
        list.add(cat("cat_prescription", "kinh-can", "Kính cận"));
        list.add(cat("cat_bluelight", "kinh-chong-anh-sang-xanh", "Chống ánh sáng xanh"));
        list.add(cat("cat_sunglasses", "kinh-ram", "Kính râm"));
        list.add(cat("cat_fashion", "kinh-thoi-trang", "Kính thời trang"));
        list.add(cat("cat_kids", "kinh-tre-em", "Kính trẻ em"));
        list.add(cat("cat_frames", "gong-kinh", "Gọng kính"));
        list.add(cat("cat_lenses", "trong-kinh", "Tròng kính"));
        list.add(cat("cat_accessories", "phu-kien", "Phụ kiện"));
        return list;
    }

    private CatalogMetadataDto.CategoryItem cat(String id, String slug, String name) {
        CatalogMetadataDto.CategoryItem c = new CatalogMetadataDto.CategoryItem();
        c.id = id;
        c.slug = slug;
        c.name = name;
        return c;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private static class CategoryAdapter extends RecyclerView.Adapter<CategoryAdapter.VH> {
        interface OnClick { void onSelect(CatalogMetadataDto.CategoryItem item); }
        private final List<CatalogMetadataDto.CategoryItem> items = new ArrayList<>();
        private final OnClick onClick;

        CategoryAdapter(OnClick onClick) { this.onClick = onClick; }

        void submitList(List<CatalogMetadataDto.CategoryItem> list) {
            items.clear();
            if (list != null) items.addAll(list);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemCategoryGridBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int pos) {
            CatalogMetadataDto.CategoryItem c = items.get(pos);
            h.b.txtCategoryName.setText(c.name);
            h.b.txtCategoryIcon.setText(resolveEmoji(c.slug != null ? c.slug : c.name));
            h.b.getRoot().setOnClickListener(v -> onClick.onSelect(c));
        }

        private String resolveEmoji(String key) {
            String k = key != null ? key.toLowerCase() : "";
            if (k.contains("ram") || k.contains("râm")) return "🕶️";
            if (k.contains("tre") || k.contains("trẻ")) return "🧒";
            if (k.contains("phu") || k.contains("phụ")) return "🧴";
            if (k.contains("xanh") || k.contains("blue")) return "💻";
            return "👓";
        }

        @Override
        public int getItemCount() { return items.size(); }

        static class VH extends RecyclerView.ViewHolder {
            final ItemCategoryGridBinding b;
            VH(ItemCategoryGridBinding b) { super(b.getRoot()); this.b = b; }
        }
    }
}
