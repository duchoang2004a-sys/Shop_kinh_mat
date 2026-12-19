package com.eyestore.core.network;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.eyestore.BuildConfig;
import com.eyestore.core.logging.Logger;
import com.eyestore.data.model.ApiResponse;
import com.eyestore.data.model.UserDto;
import com.eyestore.data.remote.AuthApi;
import okhttp3.Authenticator;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.Route;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

import java.io.IOException;
import java.util.Map;

public class TokenAuthenticator implements Authenticator {
    private final SessionManager sessionManager;

    public TokenAuthenticator(SessionManager sessionManager) {
        this.sessionManager = sessionManager;
    }

    @Nullable
    @Override
    public Request authenticate(@Nullable Route route, @NonNull Response response) throws IOException {
        if (responseCount(response) >= 2) {
            return null;
        }
        String refreshToken = sessionManager.getRefreshToken();
        if (refreshToken == null || refreshToken.isBlank()) {
            return null;
        }

        Retrofit refreshRetrofit = new Retrofit.Builder()
                .baseUrl(BuildConfig.API_BASE_URL)
                .addConverterFactory(GsonConverterFactory.create())
                .build();
        AuthApi authApi = refreshRetrofit.create(AuthApi.class);
        retrofit2.Response<ApiResponse<UserDto.AuthPayload>> refreshRes =
                authApi.refresh(Map.of("refreshToken", refreshToken)).execute();

        if (refreshRes.isSuccessful() && refreshRes.body() != null && refreshRes.body().isSuccess()) {
            UserDto.AuthPayload payload = refreshRes.body().getData();
            sessionManager.saveSession(
                    payload.user.id,
                    payload.user.fullName,
                    payload.user.email,
                    payload.user.roles,
                    payload.accessToken,
                    payload.refreshToken
            );
            Logger.i("AUTH", "Access token refreshed safely");
            return response.request().newBuilder()
                    .header("Authorization", "Bearer " + payload.accessToken)
                    .build();
        }
        sessionManager.clearSession();
        return null;
    }

    private static int responseCount(Response response) {
        int result = 1;
        while ((response = response.priorResponse()) != null) {
            result++;
        }
        return result;
    }
}
