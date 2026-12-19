package com.eyestore.ui.product;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import com.eyestore.core.constants.IntentKeys;
import com.eyestore.core.utils.ImageResourceMapper;
import com.eyestore.data.model.ProductDto;
import com.eyestore.data.repository.CompareRepository;
import com.eyestore.data.repository.ProductRepository;
import com.eyestore.data.repository.RepoCallback;
import com.eyestore.databinding.ActivityCompareBinding;
import com.eyestore.databinding.ItemCompareRowBinding;
import com.eyestore.domain.rules.CompareManager;

import java.util.ArrayList;
import java.util.List;

public class CompareActivity extends AppCompatActivity {
    private ActivityCompareBinding binding;
    private CompareRepository compareRepository;
    private ProductRepository productRepository;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityCompareBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        compareRepository = new CompareRepository(this);
        productRepository = new ProductRepository(this);

        binding.btnCompareBack.setOnClickListener(v -> finish());
        binding.btnCompareClear.setOnClickListener(v ->
                compareRepository.clearAll(new RepoCallback<>() {
                    @Override
                    public void onSuccess(List<ProductDto> data) {
                        runOnUiThread(() -> renderCompareItems(data));
                    }
                    @Override public void onError(String c, String m, boolean o) {}
                }));
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadCompare();
    }

    private void loadCompare() {
        compareRepository.getItems(new RepoCallback<>() {
            @Override
            public void onSuccess(List<ProductDto> localItems) {
                runOnUiThread(() -> renderCompareItems(localItems));
                refreshLatestStatuses(localItems);
            }
            @Override public void onError(String c, String m, boolean o) {}
        });
    }

    private void refreshLatestStatuses(List<ProductDto> localItems) {
        if (localItems == null || localItems.isEmpty()) return;
        List<ProductDto> refreshed = new ArrayList<>(localItems);
        for (int i = 0; i < localItems.size(); i++) {
            final int idx = i;
            ProductDto item = localItems.get(i);
            productRepository.getProductDetail(item.id, false, new RepoCallback<>() {
                @Override
                public void onSuccess(ProductDto latest) {
                    if (latest != null) {
                        refreshed.set(idx, latest);
                        runOnUiThread(() -> renderCompareItems(refreshed));
                    }
                }
                @Override public void onError(String c, String m, boolean o) {}
            });
        }
    }

    private void renderCompareItems(List<ProductDto> items) {
        if (binding == null) return;
        if (items == null || items.isEmpty()) {
            binding.txtCompareEmpty.setVisibility(View.VISIBLE);
            binding.txtCompareNotice.setVisibility(View.GONE);
            binding.layoutCompareHeaders.setVisibility(View.GONE);
            binding.containerCompareRows.removeAllViews();
            return;
        }

        binding.txtCompareEmpty.setVisibility(View.GONE);
        binding.layoutCompareHeaders.setVisibility(View.VISIBLE);

        List<String> inactiveIds = CompareManager.findInactiveProductIds(items);
        if (!inactiveIds.isEmpty()) {
            binding.txtCompareNotice.setText("Lưu ý: Có sản phẩm trong danh sách đã ngừng kinh doanh hoặc vừa thay đổi trạng thái.");
            binding.txtCompareNotice.setVisibility(View.VISIBLE);
        } else {
            binding.txtCompareNotice.setVisibility(View.GONE);
        }

        LinearLayout[] cards = {binding.cardCompare1, binding.cardCompare2, binding.cardCompare3};
        ImageView[] imgs = {binding.imgCompare1, binding.imgCompare2, binding.imgCompare3};
        TextView[] names = {binding.txtCompareName1, binding.txtCompareName2, binding.txtCompareName3};
        View[] removes = {binding.btnRemoveCompare1, binding.btnRemoveCompare2, binding.btnRemoveCompare3};

        for (int i = 0; i < 3; i++) {
            if (i < items.size()) {
                ProductDto p = items.get(i);
                cards[i].setVisibility(View.VISIBLE);
                ImageResourceMapper.loadProductImage(imgs[i], p);
                names[i].setText(p.name);
                cards[i].setOnClickListener(v -> {
                    Intent detail = new Intent(this, ProductDetailActivity.class);
                    detail.putExtra(IntentKeys.EXTRA_PRODUCT_ID, p.id);
                    startActivity(detail);
                });
                removes[i].setOnClickListener(v -> compareRepository.removeProduct(p.id, new RepoCallback<>() {
                    @Override
                    public void onSuccess(List<ProductDto> remaining) {
                        runOnUiThread(() -> renderCompareItems(remaining));
                    }
                    @Override public void onError(String c, String m, boolean o) {}
                }));
            } else {
                cards[i].setVisibility(View.GONE);
            }
        }

        binding.containerCompareRows.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);
        for (CompareManager.ComparisonRow row : CompareManager.buildComparisonRows(items)) {
            ItemCompareRowBinding rb = ItemCompareRowBinding.inflate(inflater, binding.containerCompareRows, false);
            rb.txtCompareAttrLabel.setText(row.label);
            bindVal(rb.txtCompareVal1, row.values, 0);
            bindVal(rb.txtCompareVal2, row.values, 1);
            bindVal(rb.txtCompareVal3, row.values, 2);
            binding.containerCompareRows.addView(rb.getRoot());
        }
    }

    private void bindVal(TextView tv, List<String> values, int idx) {
        if (idx < values.size()) {
            tv.setVisibility(View.VISIBLE);
            tv.setText(values.get(idx));
        } else {
            tv.setVisibility(View.GONE);
        }
    }
}
