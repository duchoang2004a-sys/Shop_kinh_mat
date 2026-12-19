package com.eyestore.ui.guest;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import androidx.appcompat.app.AppCompatActivity;
import com.eyestore.core.constants.ApiConstants;
import com.eyestore.core.network.SessionManager;
import com.eyestore.databinding.ActivitySplashBinding;
import com.eyestore.navigation.RoleNavigator;

public class SplashActivity extends AppCompatActivity {
    private ActivitySplashBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivitySplashBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            if (isFinishing() || isDestroyed()) return;
            SessionManager session = SessionManager.getInstance(this);
            SharedPreferences appPrefs = getSharedPreferences("eyestore_app_prefs", MODE_PRIVATE);
            boolean onboardingDone = appPrefs.getBoolean(ApiConstants.PREF_ONBOARDING_DONE, false);

            if (session.isLoggedIn() || onboardingDone) {
                RoleNavigator.navigateHome(this);
            } else {
                startActivity(new Intent(this, OnboardingActivity.class));
            }
            finish();
        }, 450);
    }
}
