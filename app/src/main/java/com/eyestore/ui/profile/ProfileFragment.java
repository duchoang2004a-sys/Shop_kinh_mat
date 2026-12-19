package com.eyestore.ui.profile;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import com.eyestore.R;
import com.eyestore.core.network.SessionManager;
import com.eyestore.data.repository.AdminRepository;
import com.eyestore.data.repository.AuthRepository;
import com.eyestore.data.repository.CompareRepository;
import com.eyestore.data.repository.RepoCallback;
import com.eyestore.databinding.FragmentProfileBinding;
import com.eyestore.navigation.RoleNavigator;
import com.eyestore.ui.MainActivity;
import com.eyestore.ui.auth.LoginActivity;
import com.eyestore.ui.product.CompareActivity;

import java.util.Set;

public class ProfileFragment extends Fragment {
    private FragmentProfileBinding binding;
    private CompareRepository compareRepository;
    private final AdminRepository adminRepository = new AdminRepository();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentProfileBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        compareRepository = new CompareRepository(requireContext());

        binding.btnProfileLogin.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), LoginActivity.class)));

        binding.btnProfileFavorites.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity main) {
                main.navigateToTab(R.id.favoritesFragment);
            }
        });

        binding.btnProfileCompare.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), CompareActivity.class)));

        binding.btnProfileOrders.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.orderHistoryFragment));

        binding.btnProfilePaymentHistory.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), PaymentHistoryActivity.class)));

        binding.btnProfileNotifications.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), NotificationsActivity.class)));

        binding.btnProfileSettings.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), SettingsActivity.class)));

        binding.btnProfileLogout.setOnClickListener(v -> {
            new AuthRepository(requireContext()).logout();
            RoleNavigator.navigateHome(requireContext());
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        if (binding == null) return;
        SessionManager session = SessionManager.getInstance(requireContext());
        boolean loggedIn = session.isLoggedIn();
        binding.txtProfileName.setText(loggedIn ? session.getFullName() : "Khách tham quan");
        binding.txtProfileRole.setText("Vai trò: " + session.getPrimaryRole());
        binding.btnProfileLogin.setVisibility(loggedIn ? View.GONE : View.VISIBLE);
        binding.btnProfileLogout.setVisibility(loggedIn ? View.VISIBLE : View.GONE);
        binding.btnProfileNotifications.setVisibility(loggedIn ? View.VISIBLE : View.GONE);
        binding.btnProfilePaymentHistory.setVisibility(loggedIn ? View.VISIBLE : View.GONE);

        compareRepository.getCompareIds(new RepoCallback<>() {
            @Override
            public void onSuccess(Set<String> ids) {
                if (!isAdded() || binding == null) return;
                requireActivity().runOnUiThread(() ->
                        binding.btnProfileCompare.setText("So sánh sản phẩm (" + ids.size() + "/3)"));
            }
            @Override public void onError(String c, String m, boolean o) {}
        });

        if (loggedIn) {
            adminRepository.getUnreadNotificationCount(new RepoCallback<>() {
                @Override
                public void onSuccess(Long count) {
                    if (!isAdded() || binding == null) return;
                    requireActivity().runOnUiThread(() -> {
                        long c = count != null ? count : 0L;
                        binding.btnProfileNotifications.setText(c > 0 ? "Thông báo (" + c + " mới)" : "Thông báo");
                    });
                }
                @Override public void onError(String c, String m, boolean o) {}
            });
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
