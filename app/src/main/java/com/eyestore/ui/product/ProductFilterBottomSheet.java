package com.eyestore.ui.product;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.eyestore.data.model.CatalogMetadataDto;
import com.eyestore.data.repository.ProductRepository;
import com.eyestore.data.repository.RepoCallback;
import com.eyestore.databinding.BottomSheetProductFilterBinding;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class ProductFilterBottomSheet extends BottomSheetDialogFragment {
    public interface FilterListener {
        void onApplyFilter(
                String brandId,
                String brandName,
                String material,
                String frameStyle,
                String color,
                BigDecimal minPrice,
                BigDecimal maxPrice,
                boolean inStockOnly,
                boolean onSaleOnly,
                String sortMode
        );
    }

    private static final String[] SORT_KEYS = {
            "featured", "bestseller", "newest", "price_asc", "price_desc", "most_viewed"
    };
    private static final String[] SORT_LABELS = {
            "Nổi bật", "Bán chạy nhất", "Hàng mới về", "Giá tăng dần", "Giá giảm dần", "Xem nhiều nhất"
    };

    private BottomSheetProductFilterBinding binding;
    private FilterListener listener;
    private final List<CatalogMetadataDto.BrandItem> brandItems = new ArrayList<>();

    public void setFilterListener(FilterListener listener) {
        this.listener = listener;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = BottomSheetProductFilterBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        binding.spinnerFilterSort.setAdapter(new ArrayAdapter<>(
                requireContext(), android.R.layout.simple_spinner_dropdown_item, SORT_LABELS));

        List<String> brandLabels = new ArrayList<>();
        brandLabels.add("Tất cả thương hiệu");
        ArrayAdapter<String> brandAdapter = new ArrayAdapter<>(
                requireContext(), android.R.layout.simple_spinner_dropdown_item, brandLabels);
        binding.spinnerFilterBrand.setAdapter(brandAdapter);

        new ProductRepository(requireContext()).getCatalogMetadata(new RepoCallback<>() {
            @Override
            public void onSuccess(CatalogMetadataDto data) {
                if (!isAdded() || binding == null || data == null || data.brands == null) return;
                requireActivity().runOnUiThread(() -> {
                    brandItems.clear();
                    brandItems.addAll(data.brands);
                    brandLabels.clear();
                    brandLabels.add("Tất cả thương hiệu");
                    for (CatalogMetadataDto.BrandItem b : brandItems) {
                        brandLabels.add(b.name);
                    }
                    brandAdapter.notifyDataSetChanged();
                });
            }
            @Override public void onError(String c, String m, boolean o) {}
        });

        binding.btnResetFilter.setOnClickListener(v -> {
            if (listener != null) {
                listener.onApplyFilter(null, null, null, null, null,
                        null, null, false, false, "featured");
            }
            dismiss();
        });

        binding.btnApplyFilter.setOnClickListener(v -> {
            int brandPos = binding.spinnerFilterBrand.getSelectedItemPosition();
            String brandId = null;
            String brandName = null;
            if (brandPos > 0 && brandPos - 1 < brandItems.size()) {
                brandId = brandItems.get(brandPos - 1).id;
                brandName = brandItems.get(brandPos - 1).name;
            }
            int sortPos = Math.max(0, Math.min(SORT_KEYS.length - 1, binding.spinnerFilterSort.getSelectedItemPosition()));
            String sortMode = SORT_KEYS[sortPos];

            BigDecimal minPrice = parseDecimal(textOrNull(binding.edtFilterMinPrice.getText()));
            BigDecimal maxPrice = parseDecimal(textOrNull(binding.edtFilterMaxPrice.getText()));

            if (listener != null) {
                listener.onApplyFilter(
                        brandId,
                        brandName,
                        textOrNull(binding.edtFilterMaterial.getText()),
                        textOrNull(binding.edtFilterStyle.getText()),
                        textOrNull(binding.edtFilterColor.getText()),
                        minPrice,
                        maxPrice,
                        binding.chkInStockOnly.isChecked(),
                        binding.chkOnSaleOnly.isChecked(),
                        sortMode
                );
            }
            dismiss();
        });
    }

    private BigDecimal parseDecimal(String raw) {
        if (raw == null) return null;
        try {
            return new BigDecimal(raw);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private String textOrNull(CharSequence cs) {
        if (cs == null) return null;
        String s = cs.toString().trim();
        return s.isEmpty() ? null : s;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
