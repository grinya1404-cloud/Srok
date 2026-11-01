package com.example.srok;

import android.content.Context;
import android.content.SharedPreferences;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.lang.reflect.Type;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class LogManager {
    private static final String PREF_NAME = "srok_logs";
    private static final String KEY_LOGS = "logs_list";
    private static final int MAX_LOGS = 100; // Храним последние 100 записей
    private final SharedPreferences prefs;
    private final Gson gson = new Gson();

    public LogManager(Context context) {
        prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public void addLog(String message) {
        List<String> logs = getLogs();
        String time = new SimpleDateFormat("dd.MM HH:mm:ss", Locale.getDefault()).format(new Date());
        logs.add(0, time + " | " + message); // Добавляем в начало (свежие сверху)
        
        // Обрезаем, если больше MAX_LOGS
        if (logs.size() > MAX_LOGS) {
            logs = logs.subList(0, MAX_LOGS);
        }
        
        prefs.edit().putString(KEY_LOGS, gson.toJson(logs)).apply();
    }

    public List<String> getLogs() {
        String json = prefs.getString(KEY_LOGS, null);
        if (json == null) return new ArrayList<>();
        Type type = new TypeToken<List<String>>(){}.getType();
        List<String> logs = gson.fromJson(json, type);
        return logs != null ? logs : new ArrayList<>();
    }

    public void clearLogs() {
        prefs.edit().remove(KEY_LOGS).apply();
    }
}