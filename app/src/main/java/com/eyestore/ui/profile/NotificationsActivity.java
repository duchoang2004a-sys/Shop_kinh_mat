package com.eyestore.ui.profile;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.eyestore.core.constants.IntentKeys;
import com.eyestore.data.model.NotificationDto;
import com.eyestore.data.repository.AdminRepository;
import com.eyestore.data.repository.RepoCallback;
import com.eyestore.databinding.ActivityNotificationsBinding;
import com.eyestore.databinding.ItemNotificationRowBinding;
import com.eyestore.domain.rules.NotificationRules;
import com.eyestore.ui.orders.OrderTrackingActivity;

import java.util.ArrayList;
import java.util.List;

public class NotificationsActivity extends AppCompatActivity {
    private ActivityNotificationsBinding binding;
    private final AdminRepository repository = new AdminRepository();
    private NotificationAdapter adapter;
    private final List<NotificationDto> items = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityNotificationsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.btnNotifBack.setOnClickListener(v -> finish());
        binding.btnMarkAllRead.setOnClickListener(v ->
                repository.markAllNotificationsRead(new RepoCallback<>() {
                    @Override
                    public void onSuccess(Boolean ok) {
                        runOnUiThread(() -> {
                            for (NotificationDto n : items) n.read = true;
                            adapter.submitList(items);
                            Toast.makeText(NotificationsActivity.this, "Đã đánh dấu đọc tất cả.", Toast.LENGTH_SHORT).show();
                        });
                    }

                    @Override
                    public void onError(String c, String m, boolean off) {
                        runOnUiThread(() -> Toast.makeText(NotificationsActivity.this, m, Toast.LENGTH_SHORT).show());
                    }
                }));

        adapter = new NotificationAdapter(n -> {
            if (!n.read) {
                n.read = true;
                adapter.submitList(items);
                repository.markNotificationRead(n.id, new RepoCallback<>() {
                    @Override public void onSuccess(Boolean data) {}
                    @Override public void onError(String c, String m, boolean off) {}
                });
            }
            String targetOrderId = NotificationRules.resolveTargetOrderId(n);
            if (targetOrderId != null) {
                Intent tracking = new Intent(this, OrderTrackingActivity.class);
                tracking.putExtra(IntentKeys.EXTRA_ORDER_ID, targetOrderId);
                startActivity(tracking);
            }
        });
        binding.recyclerNotifications.setLayoutManager(new LinearLayoutManager(this));
        binding.recyclerNotifications.setAdapter(adapter);

        loadNotifications();
    }

    private void loadNotifications() {
        repository.getNotifications(new RepoCallback<>() {
            @Override
            public void onSuccess(List<NotificationDto> data) {
                runOnUiThread(() -> {
                    items.clear();
                    if (data != null) items.addAll(data);
                    if (items.isEmpty()) {
                        binding.txtNotificationsEmpty.setVisibility(View.VISIBLE);
                    } else {
                        binding.txtNotificationsEmpty.setVisibility(View.GONE);
                        adapter.submitList(items);
                    }
                });
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {
                runOnUiThread(() -> {
                    binding.txtNotificationsEmpty.setText(message);
                    binding.txtNotificationsEmpty.setVisibility(View.VISIBLE);
                });
            }
        });
    }

    private static class NotificationAdapter extends RecyclerView.Adapter<NotificationAdapter.VH> {
        interface OnClick { void onClick(NotificationDto dto); }
        private final List<NotificationDto> list = new ArrayList<>();
        private final OnClick listener;

        NotificationAdapter(OnClick listener) { this.listener = listener; }

        void submitList(List<NotificationDto> items) {
            list.clear();
            if (items != null) list.addAll(items);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemNotificationRowBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int pos) {
            NotificationDto n = list.get(pos);
            holder.b.viewUnreadDot.setVisibility(n.read ? View.INVISIBLE : View.VISIBLE);
            holder.b.txtNotifTitle.setText(n.title);
            holder.b.txtNotifBody.setText(n.body);
            String t = n.createdAt != null && n.createdAt.length() >= 10 ? n.createdAt.substring(0, 10) : "";
            holder.b.txtNotifTime.setText(t);
            holder.b.getRoot().setAlpha(n.read ? 0.78f : 1.0f);
            holder.b.getRoot().setOnClickListener(v -> listener.onClick(n));
        }

        @Override
        public int getItemCount() { return list.size(); }

        static class VH extends RecyclerView.ViewHolder {
            final ItemNotificationRowBinding b;
            VH(ItemNotificationRowBinding b) { super(b.getRoot()); this.b = b; }
        }
    }
}
