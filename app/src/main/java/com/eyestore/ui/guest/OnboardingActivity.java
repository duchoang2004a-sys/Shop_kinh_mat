package com.eyestore.ui.guest;

import android.content.Intent;
import android.os.Bundle;
import androidx.appcompat.app.AppCompatActivity;
import com.eyestore.core.constants.ApiConstants;
import com.eyestore.databinding.ActivityOnboardingBinding;
import com.eyestore.navigation.RoleNavigator;
import com.eyestore.ui.auth.LoginActivity;

public class OnboardingActivity extends AppCompatActivity {
    private ActivityOnboardingBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityOnboardingBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.btnContinueGuest.setOnClickListener(v -> {
            markOnboardingDone();
            RoleNavigator.navigateHome(this);
            finish();
        });

        binding.btnGoLogin.setOnClickListener(v -> {
            markOnboardingDone();
            startActivity(new Intent(this, LoginActivity.class));
            finish();
        });
    }

    private void markOnboardingDone() {
        getSharedPreferences("eyestore_app_prefs", MODE_PRIVATE)
                .edit()
                .putBoolean(ApiConstants.PREF_ONBOARDING_DONE, true)
                .apply();
    }
}
