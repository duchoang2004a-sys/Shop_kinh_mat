package com.eyestore.data.repository;

import android.content.Context;
import android.content.SharedPreferences;
import com.eyestore.data.model.ProductDto;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;

public class RecentlyViewedManager {
    private static final String PREF = "eyestore_recently_viewed";
    private static final String KEY_ITEMS = "recent_products";
    private static final int MAX_RECENT = 8;
    private final SharedPreferences prefs;
    private final Gson gson = new Gson();

    public RecentlyViewedManager(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    public List<ProductDto> getRecentProducts() {
        String json = prefs.getString(KEY_ITEMS, "[]");
        try {
            Type t = new TypeToken<List<ProductDto>>() {}.getType();
            List<ProductDto> parsed = gson.fromJson(json, t);
            return parsed != null ? parsed : new ArrayList<>();
        } catch (Exception ignored) {
            return new ArrayList<>();
        }
    }

    public void recordView(ProductDto product) {
        if (product == null || product.id == null || product.id.isBlank()) return;
        List<ProductDto> list = getRecentProducts();
        list.removeIf(p -> p.id != null && p.id.equals(product.id));
        list.add(0, product);
        if (list.size() > MAX_RECENT) {
            list = new ArrayList<>(list.subList(0, MAX_RECENT));
        }
        prefs.edit().putString(KEY_ITEMS, gson.toJson(list)).apply();
    }
}
