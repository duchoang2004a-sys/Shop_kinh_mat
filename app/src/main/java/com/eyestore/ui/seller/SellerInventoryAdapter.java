package com.eyestore.ui.seller;

import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.eyestore.R;
import com.eyestore.databinding.ItemSellerInventoryRowBinding;
import com.eyestore.domain.rules.DashboardChartRules;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class SellerInventoryAdapter extends RecyclerView.Adapter<SellerInventoryAdapter.ViewHolder> {
    public interface AdjustListener {
        void onAdjust(String productId, int currentStockOnHand);
    }

    private final List<Map<String, Object>> items = new ArrayList<>();
    private final AdjustListener listener;

    public SellerInventoryAdapter(AdjustListener listener) {
        this.listener = listener;
    }

    public void submitList(List<Map<String, Object>> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(ItemSellerInventoryRowBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        var ctx = holder.itemView.getContext();
        Map<String, Object> row = items.get(position);
        String productId = row.get("productId") != null ? String.valueOf(row.get("productId")) : "-";
        int stockOnHand = toInt(row.get("stockOnHand"));
        int reserved = toInt(row.get("reservedQuantity"));
        int available = Math.max(0, stockOnHand - reserved);

        holder.binding.txtInvProductId.setText("Mã SP: " + productId);
        holder.binding.txtInvCounts.setText(
                "Thực tồn: " + stockOnHand + " • Giữ chỗ: " + reserved + " • Khả dụng: " + available);

        DashboardChartRules.StockTier tier = DashboardChartRules.classifyStockSeverity(available);
        if (tier == DashboardChartRules.StockTier.OUT_OF_STOCK) {
            holder.binding.txtInvBadge.setText("Hết hàng");
            holder.binding.txtInvBadge.setBackgroundResource(R.drawable.bg_badge_danger);
            holder.binding.txtInvBadge.setTextColor(ContextCompat.getColor(ctx, R.color.eyestore_danger));
        } else if (tier == DashboardChartRules.StockTier.LOW_STOCK) {
            holder.binding.txtInvBadge.setText("Sắp hết");
            holder.binding.txtInvBadge.setBackgroundResource(R.drawable.bg_pill_badge);
            holder.binding.txtInvBadge.setTextColor(ContextCompat.getColor(ctx, R.color.eyestore_amber));
        } else {
            holder.binding.txtInvBadge.setText("Đủ hàng");
            holder.binding.txtInvBadge.setBackgroundResource(R.drawable.bg_badge_success);
            holder.binding.txtInvBadge.setTextColor(ContextCompat.getColor(ctx, R.color.eyestore_success));
        }

        holder.binding.progressInvLevel.setProgress(
                DashboardChartRules.calculateStockProgress(available, stockOnHand));
        holder.binding.btnAdjustStock.setOnClickListener(v -> listener.onAdjust(productId, stockOnHand));
    }

    private int toInt(Object val) {
        if (val instanceof Number n) return n.intValue();
        try {
            return val != null ? Integer.parseInt(String.valueOf(val)) : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        final ItemSellerInventoryRowBinding binding;

        ViewHolder(ItemSellerInventoryRowBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
