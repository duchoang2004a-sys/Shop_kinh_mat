package com.eyestore.ui.admin;

import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.PopupMenu;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.eyestore.R;
import com.eyestore.data.model.UserDto;
import com.eyestore.databinding.ItemAdminUserRowBinding;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class AdminUserRbacAdapter extends RecyclerView.Adapter<AdminUserRbacAdapter.ViewHolder> {
    public interface RbacActionListener {
        void onOpenDetail(UserDto user);
        void onEditUserInfo(UserDto user);
        void onToggleSeller(UserDto user);
        void onToggleAdmin(UserDto user);
        void onToggleLock(UserDto user);
        void onDemoteToCustomer(UserDto user);
        void onDeleteUser(UserDto user);
    }

    private final List<UserDto> users = new ArrayList<>();
    private final RbacActionListener listener;

    public AdminUserRbacAdapter(RbacActionListener listener) {
        this.listener = listener;
    }

    public void submitList(List<UserDto> list) {
        users.clear();
        if (list != null) users.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(ItemAdminUserRowBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        UserDto u = users.get(position);
        var ctx = holder.itemView.getContext();

        String name = (u.fullName != null && !u.fullName.isBlank()) ? u.fullName : u.email;
        holder.binding.txtUserAvatar.setText(extractInitials(name));
        holder.binding.txtAdminUserName.setText(name);

        String contact = (u.email != null ? u.email : "")
                + ((u.phone != null && !u.phone.isBlank()) ? " • " + u.phone : "");
        holder.binding.txtAdminUserContact.setText(contact);

        boolean locked = "LOCKED".equalsIgnoreCase(u.status);
        holder.binding.txtAdminUserStatus.setText(locked ? "Đang khóa" : "Hoạt động");
        holder.binding.txtAdminUserStatus.setBackgroundResource(
                locked ? R.drawable.bg_badge_danger : R.drawable.bg_badge_success);
        holder.binding.txtAdminUserStatus.setTextColor(ContextCompat.getColor(
                ctx, locked ? R.color.eyestore_danger : R.color.eyestore_success));

        boolean isSeller = u.roles != null && u.roles.contains("SELLER");
        boolean isAdmin = u.roles != null && u.roles.contains("SUPER_ADMIN");
        holder.binding.txtAdminUserRoles.setText(u.roles != null && !u.roles.isEmpty()
                ? String.join(" • ", u.roles) : "CUSTOMER");
        if (isAdmin) {
            holder.binding.txtAdminUserRoles.setBackgroundResource(R.drawable.bg_badge_purple);
            holder.binding.txtAdminUserRoles.setTextColor(ContextCompat.getColor(ctx, R.color.eyestore_purple));
        } else if (isSeller) {
            holder.binding.txtAdminUserRoles.setBackgroundResource(R.drawable.bg_badge_info);
            holder.binding.txtAdminUserRoles.setTextColor(ContextCompat.getColor(ctx, R.color.eyestore_info));
        } else {
            holder.binding.txtAdminUserRoles.setBackgroundResource(R.drawable.bg_badge_neutral);
            holder.binding.txtAdminUserRoles.setTextColor(ContextCompat.getColor(ctx, R.color.eyestore_muted));
        }

        holder.binding.getRoot().setOnClickListener(v -> listener.onOpenDetail(u));
        holder.binding.btnUserMore.setOnClickListener(v -> {
            PopupMenu menu = new PopupMenu(ctx, v);
            menu.getMenu().add(0, 1, 0, "Xem chi tiết tài khoản");
            menu.getMenu().add(0, 2, 1, "Sửa tên & số điện thoại");
            menu.getMenu().add(0, 3, 2, locked ? "Mở khóa tài khoản" : "Khóa tài khoản");
            menu.getMenu().add(0, 4, 3, isSeller ? "Thu hồi quyền Seller" : "Cấp quyền Seller");
            menu.getMenu().add(0, 5, 4, isAdmin ? "Thu hồi quyền Super Admin" : "Cấp quyền Super Admin");
            menu.getMenu().add(0, 6, 5, "Hạ quyền xuống Customer");
            menu.getMenu().add(0, 7, 6, "Xóa tài khoản (Retention)");
            menu.setOnMenuItemClickListener(item -> {
                switch (item.getItemId()) {
                    case 1 -> listener.onOpenDetail(u);
                    case 2 -> listener.onEditUserInfo(u);
                    case 3 -> listener.onToggleLock(u);
                    case 4 -> listener.onToggleSeller(u);
                    case 5 -> listener.onToggleAdmin(u);
                    case 6 -> listener.onDemoteToCustomer(u);
                    case 7 -> listener.onDeleteUser(u);
                    default -> { return false; }
                }
                return true;
            });
            menu.show();
        });
    }

    private String extractInitials(String name) {
        if (name == null || name.isBlank()) return "ES";
        String[] parts = name.trim().split("\\s+");
        if (parts.length == 1) {
            return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase(Locale.ROOT);
        }
        String first = parts[0].substring(0, 1);
        String last = parts[parts.length - 1].substring(0, 1);
        return (first + last).toUpperCase(Locale.ROOT);
    }

    @Override
    public int getItemCount() {
        return users.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        final ItemAdminUserRowBinding binding;

        ViewHolder(ItemAdminUserRowBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
