package com.example.srok;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import java.time.LocalDate;
import java.util.Calendar;
import java.util.List;
import java.util.ArrayList;
import java.util.List;

public class ReminderScheduler {

  public static void scheduleAll(Context context, Card card) {
    // Если событие отложено — не ставим будильники
    if (card.postponedUntil != null && card.postponedUntil.isAfter(LocalDate.now())) {
        return;
    }

    AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
    if (alarmManager == null)
      return;

    // 1. Если пользователь поставил галочку "Не напоминать" — выходим
    if (card.noReminder)
      return;

    // 2. Если напоминаний нет, ставим по умолчанию "в день истечения" (0 дней)
    List<Integer> reminders = card.remindDays;
    if (reminders == null || reminders.isEmpty()) {
      reminders = new ArrayList<>();
      reminders.add(0);
    }

    LocalDate today = LocalDate.now();

    for (int daysBefore : reminders) {
      LocalDate triggerDate = card.expiryDate.minusDays(daysBefore);

      // Если дата напоминания в прошлом, но срок еще не наступил —
      // ставим будильник на ближайшее будущее (например, на завтра в 10:00)
      if (triggerDate.isBefore(today)) {
        // Если срок уже прошел, не ставим будильник
        if (card.expiryDate.isBefore(today))
          continue;

        // Ставим на завтра в 10:00
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_YEAR, 1);
        cal.set(Calendar.HOUR_OF_DAY, 10);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        long triggerMillis = cal.getTimeInMillis();

        setAlarm(context, alarmManager, card, daysBefore, triggerMillis);
        continue;
      }

      // Нормальная ситуация: дата напоминания в будущем
      Calendar cal = Calendar.getInstance();
      cal.set(triggerDate.getYear(), triggerDate.getMonthValue() - 1, triggerDate.getDayOfMonth(),
          10, 0, 0);
      long triggerMillis = cal.getTimeInMillis();

      setAlarm(context, alarmManager, card, daysBefore, triggerMillis);
    }
  }

  // Вынесли установку будильника в отдельный метод, чтобы не дублировать код
  private static void setAlarm(Context context, AlarmManager alarmManager, Card card,
      int daysBefore, long triggerMillis) {
    Intent intent = new Intent(context, ReminderReceiver.class);
    intent.putExtra("title", card.title);
    intent.putExtra("cardId", card.id);
    intent.putExtra("daysBefore", daysBefore);

    int requestCode = (int) (card.id + daysBefore);
    PendingIntent pendingIntent = PendingIntent.getBroadcast(context, requestCode, intent,
        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      if (alarmManager.canScheduleExactAlarms()) {
        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis,
            pendingIntent);
      } else {
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent);
      }
    } else {
      alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent);
    }
  }

  // Отмена всех будильников для карточки (при удалении или изменении)
  public static void cancelAll(Context context, Card card) {
    AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
    if (alarmManager == null || card.remindDays == null)
      return;

    for (int daysBefore : card.remindDays) {
      Intent intent = new Intent(context, ReminderReceiver.class);
      int requestCode = (int) (card.id + daysBefore);
      PendingIntent pendingIntent = PendingIntent.getBroadcast(context, requestCode, intent,
          PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
      alarmManager.cancel(pendingIntent);
    }
  }
}