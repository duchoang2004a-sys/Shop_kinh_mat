package com.eyestore.ui;

import android.os.Bundle;
import android.view.View;
import androidx.appcompat.app.AppCompatActivity;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.NavigationUI;
import com.eyestore.R;
import com.eyestore.core.utils.NetworkStateUtils;
import com.eyestore.databinding.ActivityMainBinding;

public class MainActivity extends AppCompatActivity {
    private ActivityMainBinding binding;
    private NavController navController;

    private String pendingCatalogCategoryId;
    private String pendingCatalogCategoryName;
    private String pendingCatalogQuery;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        NavHostFragment navHostFragment = (NavHostFragment) getSupportFragmentManager()
                .findFragmentById(R.id.nav_host_fragment);
        if (navHostFragment != null) {
            navController = navHostFragment.getNavController();
            NavigationUI.setupWithNavController(binding.bottomNavigation, navController);
        }

        updateOfflineBanner();
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateOfflineBanner();
    }

    public void navigateToTab(int menuItemId) {
        if (navController != null) {
            if (menuItemId == R.id.consultationFragment || menuItemId == R.id.orderHistoryFragment) {
                navController.navigate(menuItemId);
            } else {
                binding.bottomNavigation.setSelectedItemId(menuItemId);
            }
        }
    }

    public void openCatalogWithCategory(String categoryId, String categoryName) {
        this.pendingCatalogCategoryId = categoryId;
        this.pendingCatalogCategoryName = categoryName;
        this.pendingCatalogQuery = null;
        navigateToTab(R.id.productListFragment);
    }

    public void openCatalogWithSearch(String query) {
        this.pendingCatalogQuery = query;
        this.pendingCatalogCategoryId = null;
        this.pendingCatalogCategoryName = null;
        navigateToTab(R.id.productListFragment);
    }

    public String consumePendingCategoryId() {
        String id = pendingCatalogCategoryId;
        pendingCatalogCategoryId = null;
        return id;
    }

    public String consumePendingCategoryName() {
        String name = pendingCatalogCategoryName;
        pendingCatalogCategoryName = null;
        return name;
    }

    public String consumePendingQuery() {
        String q = pendingCatalogQuery;
        pendingCatalogQuery = null;
        return q;
    }

    private void updateOfflineBanner() {
        boolean online = NetworkStateUtils.isOnline(this);
        binding.txtOfflineBanner.setVisibility(online ? View.GONE : View.VISIBLE);
    }
}
