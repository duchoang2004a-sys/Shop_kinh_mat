package com.eyestore.ui.orders;

import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.eyestore.R;
import com.eyestore.core.utils.CurrencyUtils;
import com.eyestore.core.utils.ImageResourceMapper;
import com.eyestore.data.model.OrderDto;
import com.eyestore.databinding.ItemOrderRowBinding;
import com.eyestore.domain.rules.OrderFlowRules;

import java.util.ArrayList;
import java.util.List;

public class OrderAdapter extends RecyclerView.Adapter<OrderAdapter.ViewHolder> {
    public interface OnOrderClick {
        void onClick(OrderDto order);
    }

    private final List<OrderDto> items = new ArrayList<>();
    private final OnOrderClick listener;

    public OrderAdapter(OnOrderClick listener) {
        this.listener = listener;
    }

    public void submitList(List<OrderDto> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemOrderRowBinding binding = ItemOrderRowBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        OrderDto o = items.get(position);
        String thumbUrl = (o.items != null && !o.items.isEmpty()) ? o.items.get(0).imageSnapshot : null;
        ImageResourceMapper.loadImageUrl(holder.binding.imgOrderThumb, thumbUrl, R.drawable.img_product_titanium_round);

        int itemCount = 0;
        String firstItemName = "";
        if (o.items != null) {
            for (int i = 0; i < o.items.size(); i++) {
                OrderDto.OrderItemDto it = o.items.get(i);
                itemCount += it.quantity;
                if (i == 0 && it.productNameSnapshot != null) firstItemName = it.productNameSnapshot;
            }
        }
        String codeText = "#" + (o.orderCode != null ? o.orderCode : o.id)
                + (itemCount > 0 ? " • " + itemCount + " sp" : "");
        holder.binding.txtOrderCode.setText(codeText);

        holder.binding.txtOrderBadge.setText(OrderFlowRules.formatOrderStatusLabel(o.orderStatus));
        applyBadgeStyle(holder, o.orderStatus);

        StringBuilder meta = new StringBuilder();
        if (!firstItemName.isEmpty()) meta.append(firstItemName);
        if (OrderFlowRules.canCustomerPay(o.orderStatus)) {
            if (meta.length() > 0) meta.append("\n");
            meta.append("Đã duyệt • Nhấn để thanh toán");
        } else if (o.shippingAddress != null && o.shippingAddress.province != null) {
            if (meta.length() > 0) meta.append(" • ");
            meta.append(o.shippingAddress.province);
        }
        holder.binding.txtOrderStatus.setText(meta.toString());

        holder.binding.txtOrderTotal.setText(
                CurrencyUtils.formatVnd(o.totalAmount)
                        + " • " + OrderFlowRules.formatPaymentStatusLabel(o.paymentStatus));

        holder.binding.progressOrderMini.setProgress(computeProgress(o.orderStatus));
        holder.binding.getRoot().setOnClickListener(v -> listener.onClick(o));
    }

    private void applyBadgeStyle(ViewHolder holder, String status) {
        var ctx = holder.itemView.getContext();
        if ("DELIVERED".equals(status) || "PAID".equals(status)) {
            holder.binding.txtOrderBadge.setBackgroundResource(R.drawable.bg_badge_success);
            holder.binding.txtOrderBadge.setTextColor(ContextCompat.getColor(ctx, R.color.eyestore_success));
        } else if ("REJECTED".equals(status) || "CANCELLED".equals(status)
                || "EXPIRED".equals(status) || "FAILED".equals(status)) {
            holder.binding.txtOrderBadge.setBackgroundResource(R.drawable.bg_badge_danger);
            holder.binding.txtOrderBadge.setTextColor(ContextCompat.getColor(ctx, R.color.eyestore_danger));
        } else if ("SHIPPING".equals(status) || "PROCESSING".equals(status)) {
            holder.binding.txtOrderBadge.setBackgroundResource(R.drawable.bg_badge_info);
            holder.binding.txtOrderBadge.setTextColor(ContextCompat.getColor(ctx, R.color.eyestore_info));
        } else {
            holder.binding.txtOrderBadge.setBackgroundResource(R.drawable.bg_pill_badge);
            holder.binding.txtOrderBadge.setTextColor(ContextCompat.getColor(ctx, R.color.eyestore_amber));
        }
    }

    private int computeProgress(String status) {
        if (status == null) return 15;
        return switch (status) {
            case "PENDING_APPROVAL" -> 20;
            case "APPROVED_AWAITING_PAYMENT", "PAYMENT_PROCESSING" -> 40;
            case "PAID" -> 60;
            case "PROCESSING" -> 75;
            case "SHIPPING" -> 90;
            case "DELIVERED" -> 100;
            default -> 100;
        };
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        final ItemOrderRowBinding binding;

        ViewHolder(ItemOrderRowBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
