package com.eyestore.ui.consultation;

import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.eyestore.core.utils.CurrencyUtils;
import com.eyestore.data.model.ConsultationDto;
import com.eyestore.data.model.ProductDto;
import com.eyestore.databinding.ItemConsultationRowBinding;

import java.util.ArrayList;
import java.util.List;

public class ConsultationAdapter extends RecyclerView.Adapter<ConsultationAdapter.ViewHolder> {
    public interface OnRecommendationClick {
        void onSelect(ProductDto product);
    }

    private final List<ConsultationDto.Recommendation> items = new ArrayList<>();
    private final OnRecommendationClick listener;

    public ConsultationAdapter(OnRecommendationClick listener) {
        this.listener = listener;
    }

    public void submitList(List<ConsultationDto.Recommendation> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemConsultationRowBinding binding = ItemConsultationRowBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        ConsultationDto.Recommendation rec = items.get(position);
        if (rec.product == null) return;
        holder.binding.txtConsultItemName.setText(rec.product.name + " (Điểm phù hợp: " + rec.score + ")");
        holder.binding.txtConsultItemReason.setText(rec.matchReason);
        holder.binding.txtConsultItemPrice.setText(CurrencyUtils.formatVnd(rec.product.salePrice));
        holder.binding.getRoot().setOnClickListener(v -> listener.onSelect(rec.product));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        final ItemConsultationRowBinding binding;

        ViewHolder(ItemConsultationRowBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
