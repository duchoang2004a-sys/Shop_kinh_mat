package com.eyestore.ui.seller;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.eyestore.R;
import com.eyestore.core.utils.CurrencyUtils;
import com.eyestore.core.utils.ImageResourceMapper;
import com.eyestore.data.model.OrderDto;
import com.eyestore.databinding.ItemSellerOrderRowBinding;
import com.eyestore.domain.rules.OrderFlowRules;

import java.util.ArrayList;
import java.util.List;

public class SellerOrderApprovalAdapter extends RecyclerView.Adapter<SellerOrderApprovalAdapter.ViewHolder> {
    public interface ApprovalListener {
        void onViewDetail(OrderDto order);
        void onApprove(OrderDto order);
        void onReject(OrderDto order);
        void onAdvance(OrderDto order, String targetStatus);
    }

    private final List<OrderDto> items = new ArrayList<>();
    private final ApprovalListener listener;

    public SellerOrderApprovalAdapter(ApprovalListener listener) {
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
        return new ViewHolder(ItemSellerOrderRowBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        OrderDto o = items.get(position);
        String thumb = (o.items != null && !o.items.isEmpty()) ? o.items.get(0).imageSnapshot : null;
        ImageResourceMapper.loadImageUrl(holder.binding.imgSellerOrderThumb, thumb, R.drawable.img_product_titanium_round);

        holder.binding.txtSellerOrderCode.setText("#" + o.orderCode + " • " + CurrencyUtils.formatVnd(o.totalAmount));
        holder.binding.txtSellerOrderBadge.setText(OrderFlowRules.formatOrderStatusLabel(o.orderStatus));
        applyBadgeStyle(holder, o.orderStatus);

        int itemCount = 0;
        if (o.items != null) {
            for (OrderDto.OrderItemDto it : o.items) itemCount += it.quantity;
        }
        StringBuilder meta = new StringBuilder();
        if (o.shippingAddress != null) {
            meta.append(o.shippingAddress.recipientName).append(" • ").append(o.shippingAddress.recipientPhone);
        }
        if (itemCount > 0) {
            if (meta.length() > 0) meta.append(" • ");
            meta.append(itemCount).append(" sp");
        }
        meta.append("\nTT: ").append(OrderFlowRules.formatPaymentStatusLabel(o.paymentStatus));
        holder.binding.txtSellerOrderMeta.setText(meta.toString());

        boolean pending = OrderFlowRules.canSellerApproveOrReject(o.orderStatus);
        holder.binding.btnApproveOrder.setVisibility(pending ? View.VISIBLE : View.GONE);
        holder.binding.btnRejectOrder.setVisibility(pending ? View.VISIBLE : View.GONE);
        holder.binding.btnApproveOrder.setEnabled(true);
        holder.binding.btnRejectOrder.setEnabled(true);

        holder.binding.btnApproveOrder.setOnClickListener(v -> {
            holder.binding.btnApproveOrder.setEnabled(false);
            listener.onApprove(o);
        });
        holder.binding.btnRejectOrder.setOnClickListener(v -> listener.onReject(o));
        holder.binding.btnViewOrderDetail.setOnClickListener(v -> listener.onViewDetail(o));
        holder.binding.getRoot().setOnClickListener(v -> listener.onViewDetail(o));

        String nextStatus = OrderFlowRules.nextFulfillmentStatus(o.orderStatus);
        if (nextStatus != null) {
            holder.binding.btnAdvanceOrder.setVisibility(View.VISIBLE);
            holder.binding.btnAdvanceOrder.setEnabled(true);
            String label = switch (nextStatus) {
                case "PROCESSING" -> "Đóng gói";
                case "SHIPPING" -> "Giao hàng";
                default -> "Hoàn tất";
            };
            holder.binding.btnAdvanceOrder.setText(label);
            holder.binding.btnAdvanceOrder.setOnClickListener(v -> {
                holder.binding.btnAdvanceOrder.setEnabled(false);
                listener.onAdvance(o, nextStatus);
            });
        } else {
            holder.binding.btnAdvanceOrder.setVisibility(View.GONE);
        }
    }

    private void applyBadgeStyle(ViewHolder holder, String status) {
        var ctx = holder.itemView.getContext();
        if ("DELIVERED".equals(status) || "PAID".equals(status)) {
            holder.binding.txtSellerOrderBadge.setBackgroundResource(R.drawable.bg_badge_success);
            holder.binding.txtSellerOrderBadge.setTextColor(ContextCompat.getColor(ctx, R.color.eyestore_success));
        } else if ("REJECTED".equals(status) || "CANCELLED".equals(status)
                || "EXPIRED".equals(status) || "FAILED".equals(status)) {
            holder.binding.txtSellerOrderBadge.setBackgroundResource(R.drawable.bg_badge_danger);
            holder.binding.txtSellerOrderBadge.setTextColor(ContextCompat.getColor(ctx, R.color.eyestore_danger));
        } else if ("SHIPPING".equals(status) || "PROCESSING".equals(status)) {
            holder.binding.txtSellerOrderBadge.setBackgroundResource(R.drawable.bg_badge_info);
            holder.binding.txtSellerOrderBadge.setTextColor(ContextCompat.getColor(ctx, R.color.eyestore_info));
        } else {
            holder.binding.txtSellerOrderBadge.setBackgroundResource(R.drawable.bg_pill_badge);
            holder.binding.txtSellerOrderBadge.setTextColor(ContextCompat.getColor(ctx, R.color.eyestore_amber));
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        final ItemSellerOrderRowBinding binding;

        ViewHolder(ItemSellerOrderRowBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
