package com.example.srok;

import android.content.Context;
import android.content.SharedPreferences;

public class SettingsManager {
    private static final String PREF_NAME = "srok_settings";
    private static final String KEY_RED_DAYS = "red_days";
    private static final String KEY_YELLOW_DAYS = "yellow_days";

    private final SharedPreferences prefs;

    public SettingsManager(Context context) {
        prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    // По умолчанию: красный за 7 дней, жёлтый за 90 дней
    public int getRedDays() {
        return prefs.getInt(KEY_RED_DAYS, 7);
    }

    public void setRedDays(int days) {
        prefs.edit().putInt(KEY_RED_DAYS, days).apply();
    }

    public int getYellowDays() {
        return prefs.getInt(KEY_YELLOW_DAYS, 90);
    }

    public void setYellowDays(int days) {
        prefs.edit().putInt(KEY_YELLOW_DAYS, days).apply();
    }
}