package com.eyestore.core.network;

import android.content.Context;
import com.eyestore.BuildConfig;
import okhttp3.OkHttpClient;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

import java.util.concurrent.TimeUnit;

public final class ApiClient {
    private static Retrofit retrofit;

    private ApiClient() {}

    public static synchronized void init(Context context) {
        SessionManager sessionManager = SessionManager.getInstance(context);
        HttpLoggingInterceptor logging = new HttpLoggingInterceptor();
        logging.setLevel(HttpLoggingInterceptor.Level.BASIC);
        logging.redactHeader("Authorization");

        OkHttpClient client = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .addInterceptor(new AuthInterceptor(sessionManager))
                .addInterceptor(logging)
                .authenticator(new TokenAuthenticator(sessionManager))
                .build();

        retrofit = new Retrofit.Builder()
                .baseUrl(BuildConfig.API_BASE_URL)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build();
    }

    public static <T> T create(Class<T> serviceClass) {
        if (retrofit == null) {
            throw new IllegalStateException("ApiClient.init(context) must be called before create()");
        }
        return retrofit.create(serviceClass);
    }
}
