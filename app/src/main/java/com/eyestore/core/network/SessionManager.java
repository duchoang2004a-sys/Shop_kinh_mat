package com.eyestore.core.network;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.security.crypto.EncryptedSharedPreferences;
import androidx.security.crypto.MasterKey;
import com.eyestore.core.constants.RoleConstants;
import com.eyestore.core.logging.Logger;
import com.eyestore.core.utils.PendingPurchaseIntent;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class SessionManager {
    private static final String PREF_NAME = "eyestore_secure_session";
    private static final String KEY_ACCESS = "access_token";
    private static final String KEY_REFRESH = "refresh_token";
    private static final String KEY_USER_ID = "user_id";
    private static final String KEY_FULL_NAME = "full_name";
    private static final String KEY_EMAIL = "email";
    private static final String KEY_ROLES = "roles";

    private static SessionManager instance;
    private final SharedPreferences prefs;
    private PendingPurchaseIntent pendingPurchaseIntent;

    private SessionManager(Context context) {
        SharedPreferences sp;
        try {
            MasterKey masterKey = new MasterKey.Builder(context.getApplicationContext())
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build();
            sp = EncryptedSharedPreferences.create(
                    context.getApplicationContext(),
                    PREF_NAME,
                    masterKey,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            );
        } catch (Exception e) {
            Logger.w("AUTH", "Falling back to private SharedPreferences for session");
            sp = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        }
        this.prefs = sp;
    }

    public static synchronized SessionManager getInstance(Context context) {
        if (instance == null) {
            instance = new SessionManager(context);
        }
        return instance;
    }

    public void saveSession(String userId, String fullName, String email, List<String> roles,
                            String accessToken, String refreshToken) {
        prefs.edit()
                .putString(KEY_USER_ID, userId)
                .putString(KEY_FULL_NAME, fullName)
                .putString(KEY_EMAIL, email)
                .putStringSet(KEY_ROLES, roles != null ? new HashSet<>(roles) : Collections.emptySet())
                .putString(KEY_ACCESS, accessToken)
                .putString(KEY_REFRESH, refreshToken)
                .apply();
    }

    public void clearSession() {
        prefs.edit().clear().apply();
        pendingPurchaseIntent = null;
    }

    public boolean isLoggedIn() {
        return getAccessToken() != null && !getAccessToken().isBlank();
    }

    public String getAccessToken() { return prefs.getString(KEY_ACCESS, null); }
    public String getRefreshToken() { return prefs.getString(KEY_REFRESH, null); }
    public String getUserId() { return prefs.getString(KEY_USER_ID, null); }
    public String getFullName() { return prefs.getString(KEY_FULL_NAME, ""); }
    public String getEmail() { return prefs.getString(KEY_EMAIL, ""); }

    public Set<String> getRoles() {
        return prefs.getStringSet(KEY_ROLES, Collections.emptySet());
    }

    public String getPrimaryRole() {
        Set<String> roles = getRoles();
        if (roles.contains(RoleConstants.SUPER_ADMIN)) return RoleConstants.SUPER_ADMIN;
        if (roles.contains(RoleConstants.SELLER)) return RoleConstants.SELLER;
        if (roles.contains(RoleConstants.CUSTOMER)) return RoleConstants.CUSTOMER;
        return RoleConstants.GUEST;
    }

    public com.eyestore.data.model.UserDto getUser() {
        if (!isLoggedIn()) return null;
        com.eyestore.data.model.UserDto u = new com.eyestore.data.model.UserDto();
        u.id = getUserId();
        u.fullName = getFullName();
        u.email = getEmail();
        u.roles = new java.util.ArrayList<>(getRoles());
        return u;
    }

    public void setPendingPurchaseIntent(PendingPurchaseIntent intent) {
        this.pendingPurchaseIntent = intent;
    }

    public PendingPurchaseIntent consumePendingPurchaseIntent() {
        PendingPurchaseIntent copy = this.pendingPurchaseIntent;
        this.pendingPurchaseIntent = null;
        return copy;
    }
}
