package com.example.srok;

import android.content.Context;
import android.content.SharedPreferences;

public class SettingsManager {
  private static final String PREF_NAME = "srok_settings";
  private static final String KEY_RED_DAYS = "red_days";
  private static final String KEY_YELLOW_DAYS = "yellow_days";
  private final SharedPreferences prefs;

  private static final String KEY_HOUR = "notify_hour";
  private static final String KEY_MINUTE = "notify_minute";
  private static final String KEY_CHECK_HOUR = "check_hour";
  private static final String KEY_CHECK_MINUTE = "check_minute";

  // По умолчанию 20:00
  public int getCheckHour() {
    return prefs.getInt(KEY_CHECK_HOUR, 20);
  }

  public void setCheckHour(int hour) {
    prefs.edit().putInt(KEY_CHECK_HOUR, hour).apply();
  }

  public int getCheckMinute() {
    return prefs.getInt(KEY_CHECK_MINUTE, 0);
  }

  public void setCheckMinute(int minute) {
    prefs.edit().putInt(KEY_CHECK_MINUTE, minute).apply();
  }

  // По умолчанию 10:00
  public int getHour() {
    return prefs.getInt(KEY_HOUR, 10);
  }

  public void setHour(int hour) {
    prefs.edit().putInt(KEY_HOUR, hour).apply();
  }

  public int getMinute() {
    return prefs.getInt(KEY_MINUTE, 0);
  }

  public void setMinute(int minute) {
    prefs.edit().putInt(KEY_MINUTE, minute).apply();
  }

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