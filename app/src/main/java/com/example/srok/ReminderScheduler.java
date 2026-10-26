package com.example.srok;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Calendar;
import java.util.List;

public class ReminderScheduler {

    public static void scheduleAll(Context context, Card card) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null || card.remindDays == null) return;

        for (int daysBefore : card.remindDays) {
            LocalDate triggerDate = card.expiryDate.minusDays(daysBefore);
            // Ставим будильник только на будущие даты
            if (triggerDate.isBefore(LocalDate.now())) continue;

            // Превращаем LocalDate в миллисекунды (ставим на 10:00 утра)
            Calendar cal = Calendar.getInstance();
            cal.set(triggerDate.getYear(), triggerDate.getMonthValue() - 1, triggerDate.getDayOfMonth(), 10, 0, 0);
            long triggerMillis = cal.getTimeInMillis();

            Intent intent = new Intent(context, ReminderReceiver.class);
            intent.putExtra("title", card.title);
            intent.putExtra("cardId", card.id);
            intent.putExtra("daysBefore", daysBefore);

            // Уникальный requestCode для каждого будильника (чтобы не перезаписывались)
            int requestCode = (int) (card.id + daysBefore);
            
            PendingIntent pendingIntent = PendingIntent.getBroadcast(
                    context, requestCode, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
            );

            // Проверка на разрешение точных будильников (Android 12+)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent);
                } else {
                    // Если разрешения нет, ставим неточный будильник
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent);
                }
            } else {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent);
            }
        }
    }

    // Отмена всех будильников для карточки (при удалении или изменении)
    public static void cancelAll(Context context, Card card) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null || card.remindDays == null) return;

        for (int daysBefore : card.remindDays) {
            Intent intent = new Intent(context, ReminderReceiver.class);
            int requestCode = (int) (card.id + daysBefore);
            PendingIntent pendingIntent = PendingIntent.getBroadcast(
                    context, requestCode, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
            );
            alarmManager.cancel(pendingIntent);
        }
    }
}