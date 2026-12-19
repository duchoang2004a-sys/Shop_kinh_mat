package com.eyestore.ui.seller;

import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.eyestore.R;
import com.eyestore.core.utils.CurrencyUtils;
import com.eyestore.core.utils.ImageResourceMapper;
import com.eyestore.data.model.ProductDto;
import com.eyestore.databinding.ItemSellerProductRowBinding;
import com.eyestore.domain.rules.DashboardChartRules;

import java.util.ArrayList;
import java.util.List;

public class SellerProductAdapter extends RecyclerView.Adapter<SellerProductAdapter.ViewHolder> {
    public interface ProductActionListener {
        void onEdit(ProductDto product);
        void onDelete(ProductDto product);
    }

    private final List<ProductDto> items = new ArrayList<>();
    private final ProductActionListener listener;

    public SellerProductAdapter(ProductActionListener listener) {
        this.listener = listener;
    }

    public void submitList(List<ProductDto> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(ItemSellerProductRowBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        ProductDto p = items.get(position);
        var ctx = holder.itemView.getContext();
        ImageResourceMapper.loadProductImage(holder.binding.imgSellerProdThumb, p);
        holder.binding.txtSellerProdTitle.setText(p.name);
        holder.binding.txtSellerProdMeta.setText(
                p.sku + " • " + CurrencyUtils.formatVnd(p.salePrice)
                        + " • Khả dụng: " + p.availableQuantity + "/" + p.stockOnHand);

        DashboardChartRules.StockTier tier = DashboardChartRules.classifyStockSeverity(p.availableQuantity);
        if ("INACTIVE".equalsIgnoreCase(p.status)) {
            holder.binding.txtSellerProdBadge.setText("Đã ẩn");
            holder.binding.txtSellerProdBadge.setBackgroundResource(R.drawable.bg_badge_neutral);
            holder.binding.txtSellerProdBadge.setTextColor(ContextCompat.getColor(ctx, R.color.eyestore_muted));
        } else if (tier == DashboardChartRules.StockTier.OUT_OF_STOCK) {
            holder.binding.txtSellerProdBadge.setText("Hết hàng");
            holder.binding.txtSellerProdBadge.setBackgroundResource(R.drawable.bg_badge_danger);
            holder.binding.txtSellerProdBadge.setTextColor(ContextCompat.getColor(ctx, R.color.eyestore_danger));
        } else if (tier == DashboardChartRules.StockTier.LOW_STOCK) {
            holder.binding.txtSellerProdBadge.setText("Sắp hết");
            holder.binding.txtSellerProdBadge.setBackgroundResource(R.drawable.bg_pill_badge);
            holder.binding.txtSellerProdBadge.setTextColor(ContextCompat.getColor(ctx, R.color.eyestore_amber));
        } else {
            holder.binding.txtSellerProdBadge.setText("Sẵn kho");
            holder.binding.txtSellerProdBadge.setBackgroundResource(R.drawable.bg_badge_success);
            holder.binding.txtSellerProdBadge.setTextColor(ContextCompat.getColor(ctx, R.color.eyestore_success));
        }

        holder.binding.progressSellerProdStock.setProgress(
                DashboardChartRules.calculateStockProgress(p.availableQuantity, p.stockOnHand));
        holder.binding.btnEditProduct.setOnClickListener(v -> listener.onEdit(p));
        holder.binding.btnDeleteProduct.setOnClickListener(v -> listener.onDelete(p));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        final ItemSellerProductRowBinding binding;

        ViewHolder(ItemSellerProductRowBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
