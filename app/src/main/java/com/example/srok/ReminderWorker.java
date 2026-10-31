package com.example.srok;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import java.time.LocalDate;

public class ReminderWorker extends Worker {

    private static final String PREF_NAME = "srok_shown_notifications";
    private static final String KEY_PREFIX = "last_shown_";

    public ReminderWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        String title = getInputData().getString("title");
        long cardId = getInputData().getLong("cardId", 0);

        // Проверяем, не показывали ли мы уже уведомление для этой карточки СЕГОДНЯ
        SharedPreferences prefs = getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        String key = KEY_PREFIX + cardId;
        String lastShownDate = prefs.getString(key, null);
        String today = LocalDate.now().toString();

        if (lastShownDate != null && lastShownDate.equals(today)) {
            // Уведомление уже было показано сегодня — выходим
            return Result.success();
        }

        // Показываем уведомление
        showNotification(title, cardId);

        // Сохраняем дату показа
        prefs.edit().putString(key, today).apply();

        return Result.success();
    }

    private void showNotification(String title, long cardId) {
        Context context = getApplicationContext();
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        String channelId = "srok_reminders";

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(channelId, "Напоминания", NotificationManager.IMPORTANCE_HIGH);
            manager.createNotificationChannel(channel);
        }

        Intent intent = new Intent(context, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        PendingIntent pendingIntent = PendingIntent.getActivity(context, (int) cardId, intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, channelId)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText("Напоминание (страховка)")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true);

        manager.notify((int) cardId + 10000, builder.build()); // Другой ID, чтобы не перезаписать основной
    }
}