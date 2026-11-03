package com.example.srok;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import androidx.core.app.NotificationCompat;

import java.time.LocalDate;

public class ReminderReceiver extends BroadcastReceiver {

    private static final String CHANNEL_ID = "srok_reminders";

    @Override
    public void onReceive(Context context, Intent intent) {
        String title = intent.getStringExtra("title");
        long cardId = intent.getLongExtra("cardId", 0);
        int daysBefore = intent.getIntExtra("daysBefore", 0);
        String type = intent.getStringExtra("type");
        String expiryStr = intent.getStringExtra("expiryDate");

        if (type == null) type = "EXPIRY";
        LocalDate expiryDate = expiryStr != null ? LocalDate.parse(expiryStr) : LocalDate.now();

        LogManager logManager = new LogManager(context);
        logManager.addLog("Сработал основной будильник (" + type + "): " + title);

        // Создаем канал уведомлений
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID, "Напоминания о сроках", NotificationManager.IMPORTANCE_HIGH);
            manager.createNotificationChannel(channel);
        }

        // Открываем MainActivity при клике
        Intent mainIntent = new Intent(context, MainActivity.class);
        mainIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        PendingIntent pendingIntent = PendingIntent.getActivity(context, (int) cardId, mainIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        // Формируем текст через хелпер
        String text;
        if ("OVERDUE".equals(type)) {
            text = "⏰ ПРОСРОЧЕНО: " + title;
        } else {
            text = NotificationTextHelper.getText(type, expiryDate, daysBefore);
        }

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(text))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true);

        manager.notify((int) cardId, builder.build());

        // Сохраняем дату показа (чтобы WorkManager не дублировал)
        SharedPreferences prefs = context.getSharedPreferences("srok_shown_notifications", Context.MODE_PRIVATE);
        prefs.edit().putString("last_shown_" + cardId, LocalDate.now().toString()).apply();
    }
}