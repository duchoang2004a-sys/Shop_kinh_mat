package com.eyestore;

import android.app.Application;
import com.eyestore.core.logging.Logger;
import com.eyestore.core.network.ApiClient;

public class EyeStoreApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        Logger.init(this);
        ApiClient.init(this);
        Logger.i("AUTH", "EyeStore Android application initialized");
    }
}
