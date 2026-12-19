package com.eyestore.ui.home;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.eyestore.R;
import com.eyestore.core.utils.CurrencyUtils;
import com.eyestore.core.utils.ImageResourceMapper;
import com.eyestore.data.model.ProductDto;
import com.eyestore.databinding.ItemProductCardBinding;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ProductAdapter extends RecyclerView.Adapter<ProductAdapter.ViewHolder> {
    public interface OnProductClickListener {
        void onProductClick(ProductDto product);
    }

    public interface OnProductActionListener {
        void onToggleFavorite(ProductDto product, boolean currentlyFavorite);
        void onToggleCompare(ProductDto product);
    }

    private final List<ProductDto> items = new ArrayList<>();
    private final Set<String> favoriteIds = new HashSet<>();
    private final Set<String> compareIds = new HashSet<>();
    private final OnProductClickListener listener;
    private OnProductActionListener actionListener;

    public ProductAdapter(OnProductClickListener listener) {
        this.listener = listener;
    }

    public void setActionListener(OnProductActionListener actionListener) {
        this.actionListener = actionListener;
        notifyDataSetChanged();
    }

    public void setFavoriteIds(Set<String> ids) {
        favoriteIds.clear();
        if (ids != null) favoriteIds.addAll(ids);
        notifyDataSetChanged();
    }

    public void setCompareIds(Set<String> ids) {
        compareIds.clear();
        if (ids != null) compareIds.addAll(ids);
        notifyDataSetChanged();
    }

    public void submitList(List<ProductDto> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemProductCardBinding binding = ItemProductCardBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        ProductDto p = items.get(position);
        ImageResourceMapper.loadProductImage(holder.binding.imgProductThumb, p);
        holder.binding.txtItemName.setText(p.name);
        String meta = (p.brandName != null ? p.brandName : "")
                + (p.material != null && !p.material.isBlank() ? " • " + p.material : "");
        holder.binding.txtItemMeta.setText(meta);
        holder.binding.txtItemPrice.setText(CurrencyUtils.formatVnd(p.salePrice));

        if (p.availableQuantity <= 0) {
            holder.binding.txtItemStock.setText("Hết hàng");
            holder.binding.txtItemStock.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.eyestore_danger));
        } else if (p.availableQuantity <= 5) {
            holder.binding.txtItemStock.setText("Còn ít (" + p.availableQuantity + ")");
            holder.binding.txtItemStock.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.eyestore_amber));
        } else {
            holder.binding.txtItemStock.setText("Còn hàng");
            holder.binding.txtItemStock.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.eyestore_success));
        }

        if (p.highlightBadge != null && !p.highlightBadge.isBlank()) {
            holder.binding.txtItemBadge.setText(p.highlightBadge);
            holder.binding.txtItemBadge.setVisibility(View.VISIBLE);
        } else if (p.discountPercent > 0) {
            holder.binding.txtItemBadge.setText("-" + p.discountPercent + "%");
            holder.binding.txtItemBadge.setVisibility(View.VISIBLE);
        } else {
            holder.binding.txtItemBadge.setVisibility(View.GONE);
        }

        boolean isFav = p.id != null && favoriteIds.contains(p.id);
        holder.binding.btnToggleFav.setText(isFav ? "♥" : "♡");

        boolean isCompared = p.id != null && compareIds.contains(p.id);
        holder.binding.btnToggleCompare.setText(isCompared ? "✓ SS" : "+ SS");
        holder.binding.btnToggleCompare.setBackgroundResource(
                isCompared ? R.drawable.bg_badge_success : R.drawable.bg_badge_neutral);

        holder.binding.btnToggleFav.setVisibility(actionListener != null ? View.VISIBLE : View.GONE);
        holder.binding.btnToggleCompare.setVisibility(actionListener != null ? View.VISIBLE : View.GONE);

        holder.binding.btnToggleFav.setOnClickListener(v -> {
            if (actionListener != null) actionListener.onToggleFavorite(p, isFav);
        });
        holder.binding.btnToggleCompare.setOnClickListener(v -> {
            if (actionListener != null) actionListener.onToggleCompare(p);
        });
        holder.binding.getRoot().setOnClickListener(v -> listener.onProductClick(p));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        final ItemProductCardBinding binding;

        ViewHolder(ItemProductCardBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
