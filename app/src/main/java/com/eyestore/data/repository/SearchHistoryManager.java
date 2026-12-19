package com.eyestore.data.repository;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class SearchHistoryManager {
    private static final String PREF = "eyestore_search_history";
    private static final String KEY_HISTORY = "queries";
    private static final int MAX_ITEMS = 8;
    private static final String DELIM = "\u001F";
    private final SharedPreferences prefs;

    public SearchHistoryManager(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    public List<String> getHistory() {
        String raw = prefs.getString(KEY_HISTORY, "");
        if (raw == null || raw.isBlank()) return new ArrayList<>();
        List<String> out = new ArrayList<>();
        for (String part : Arrays.asList(raw.split(DELIM))) {
            if (!part.isBlank()) out.add(part);
        }
        return out;
    }

    public void recordQuery(String query) {
        if (query == null) return;
        String clean = query.trim();
        if (clean.length() < 2) return;
        List<String> current = getHistory();
        current.removeIf(q -> q.equalsIgnoreCase(clean));
        current.add(0, clean);
        if (current.size() > MAX_ITEMS) {
            current = new ArrayList<>(current.subList(0, MAX_ITEMS));
        }
        prefs.edit().putString(KEY_HISTORY, String.join(DELIM, current)).apply();
    }

    public void clearHistory() {
        prefs.edit().remove(KEY_HISTORY).apply();
    }
}
