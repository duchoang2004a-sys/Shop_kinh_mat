package com.eyestore.ui.cart;

import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.eyestore.core.utils.CurrencyUtils;
import com.eyestore.data.model.CartItemDto;
import com.eyestore.databinding.ItemCartRowBinding;

import java.util.ArrayList;
import java.util.List;

public class CartAdapter extends RecyclerView.Adapter<CartAdapter.ViewHolder> {
    public interface CartActionListener {
        void onQuantityChange(CartItemDto item, int newQty);
        void onRemove(CartItemDto item);
    }

    private final List<CartItemDto> items = new ArrayList<>();
    private final CartActionListener listener;

    public CartAdapter(CartActionListener listener) {
        this.listener = listener;
    }

    public void submitList(List<CartItemDto> newItems) {
        items.clear();
        if (newItems != null) items.addAll(newItems);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemCartRowBinding binding = ItemCartRowBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        CartItemDto item = items.get(position);
        holder.binding.txtCartItemName.setText(item.name + " (" + item.lensOption + ")");
        holder.binding.txtCartItemPrice.setText(CurrencyUtils.formatVnd(item.lineTotal)
                + (item.priceChanged ? " (Giá mới cập nhật)" : ""));
        holder.binding.txtCartQty.setText(String.valueOf(item.quantity));

        holder.binding.btnCartMinus.setOnClickListener(v -> {
            if (item.quantity > 1) listener.onQuantityChange(item, item.quantity - 1);
        });
        holder.binding.btnCartPlus.setOnClickListener(v -> {
            if (item.quantity < item.availableQuantity) listener.onQuantityChange(item, item.quantity + 1);
        });
        holder.binding.btnCartRemove.setOnClickListener(v -> listener.onRemove(item));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        final ItemCartRowBinding binding;

        ViewHolder(ItemCartRowBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
