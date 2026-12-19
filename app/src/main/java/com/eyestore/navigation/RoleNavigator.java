package com.eyestore.navigation;

import android.content.Context;
import android.content.Intent;
import com.eyestore.core.constants.RoleConstants;
import com.eyestore.core.network.SessionManager;
import com.eyestore.ui.MainActivity;
import com.eyestore.ui.admin.SuperAdminDashboardActivity;
import com.eyestore.ui.seller.SellerDashboardActivity;

public final class RoleNavigator {
    private RoleNavigator() {}

    public static Intent resolveHomeIntent(Context context) {
        String primaryRole = SessionManager.getInstance(context).getPrimaryRole();
        Class<?> target;
        if (RoleConstants.SUPER_ADMIN.equals(primaryRole)) {
            target = SuperAdminDashboardActivity.class;
        } else if (RoleConstants.SELLER.equals(primaryRole)) {
            target = SellerDashboardActivity.class;
        } else {
            target = MainActivity.class;
        }
        Intent intent = new Intent(context, target);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        return intent;
    }

    public static void navigateHome(Context context) {
        context.startActivity(resolveHomeIntent(context));
    }
}
