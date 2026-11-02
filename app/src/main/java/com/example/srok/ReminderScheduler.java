package com.example.srok;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import androidx.work.Data;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;

import java.time.LocalDate;
import java.util.Calendar;
import java.util.List;
import java.util.concurrent.TimeUnit;

public class ReminderScheduler {

  public static void scheduleAll(Context context, Card card) {
    AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
    if (alarmManager == null)
      return;

    // Если карточка в "Прошлом" или стоит "Не напоминать" — ничего не ставим
    if (EventManager.isInPast(card)) {
      new LogManager(context).addLog("Будильники не ставятся (карточка в прошлом): " + card.title);
      return;
    }
    if (card.noReminder)
      return;

    LogManager logManager = new LogManager(context);
    logManager.addLog("Установка будильников для: " + card.title);

    SettingsManager settings = new SettingsManager(context);
    int notifyHour = settings.getHour();
    int notifyMinute = settings.getMinute();

    // 1. Отложка
    if (card.postponedUntil != null && card.postponedUntil.isAfter(LocalDate.now())) {
      Calendar cal = Calendar.getInstance();
      cal.set(card.postponedUntil.getYear(), card.postponedUntil.getMonthValue() - 1,
          card.postponedUntil.getDayOfMonth(), notifyHour, notifyMinute, 0);
      long triggerMillis = cal.getTimeInMillis();

      Intent intent = new Intent(context, ReminderReceiver.class);
      intent.putExtra("title", card.title);
      intent.putExtra("cardId", card.id);
      intent.putExtra("daysBefore", 0);

      int requestCode = (int) (card.id + 99999);
      PendingIntent pendingIntent = PendingIntent.getBroadcast(context, requestCode, intent,
          PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

      logManager.addLog(
          "Установлен будильник на " + card.postponedUntil + " (отложка) для " + card.title);
      setAlarm(context, alarmManager, triggerMillis, pendingIntent);
      scheduleBackupWork(context, card.title, card.id, triggerMillis);
    }

    // 2. Срок
    LocalDate expiryDate = card.expiryDate;
    if (!expiryDate.isBefore(LocalDate.now())) {
      Calendar cal = Calendar.getInstance();
      cal.set(expiryDate.getYear(), expiryDate.getMonthValue() - 1, expiryDate.getDayOfMonth(),
          notifyHour, notifyMinute, 0);
      long triggerMillis = cal.getTimeInMillis();

      Intent intent = new Intent(context, ReminderReceiver.class);
      intent.putExtra("title", card.title);
      intent.putExtra("cardId", card.id);
      intent.putExtra("daysBefore", 0);

      int requestCode = (int) (card.id + 88888);
      PendingIntent pendingIntent = PendingIntent.getBroadcast(context, requestCode, intent,
          PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

      logManager.addLog("Установлен будильник на " + expiryDate + " (сам срок) для " + card.title);
      setAlarm(context, alarmManager, triggerMillis, pendingIntent);
      scheduleBackupWork(context, card.title, card.id, triggerMillis);
    }

    // 3. Напоминания
    List<Integer> reminders = card.remindDays;
    if (reminders == null || reminders.isEmpty())
      return;

    LocalDate today = LocalDate.now();
    for (int daysBefore : reminders) {
      LocalDate triggerDate = card.expiryDate.minusDays(daysBefore);
      Calendar cal = Calendar.getInstance();
      long triggerMillis;

      if (triggerDate.isBefore(today)) {
        if (card.expiryDate.isBefore(today))
          continue;
        cal.add(Calendar.DAY_OF_YEAR, 1);
        cal.set(Calendar.HOUR_OF_DAY, notifyHour);
        cal.set(Calendar.MINUTE, notifyMinute);
        cal.set(Calendar.SECOND, 0);
      } else {
        cal.set(triggerDate.getYear(), triggerDate.getMonthValue() - 1, triggerDate.getDayOfMonth(),
            notifyHour, notifyMinute, 0);
      }
      triggerMillis = cal.getTimeInMillis();

      Intent intent = new Intent(context, ReminderReceiver.class);
      intent.putExtra("title", card.title);
      intent.putExtra("cardId", card.id);
      intent.putExtra("daysBefore", daysBefore);

      int requestCode = (int) (card.id + daysBefore);
      PendingIntent pendingIntent = PendingIntent.getBroadcast(context, requestCode, intent,
          PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

      logManager.addLog("Установлен будильник на " + triggerDate + " (за " + daysBefore
          + " дн.) для " + card.title);
      setAlarm(context, alarmManager, triggerMillis, pendingIntent);
      scheduleBackupWork(context, card.title, card.id, triggerMillis);
    }
  }

  // ЕДИНЫЙ МЕТОД ОТМЕНЫ
  public static void cancelAll(Context context, Card card) {
    AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
    if (alarmManager == null)
      return;

    LogManager logManager = new LogManager(context);

    // 1. Отменяем AlarmManager
    cancelAlarm(alarmManager, context, card.id + 99999); // отложка
    cancelAlarm(alarmManager, context, card.id + 88888); // срок
    if (card.remindDays != null) {
      for (int daysBefore : card.remindDays) {
        cancelAlarm(alarmManager, context, card.id + daysBefore);
      }
    }

    // 2. Отменяем WorkManager по тегу
    WorkManager.getInstance(context).cancelAllWorkByTag("backup_card_" + card.id);

    logManager.addLog("Отменены все будильники и страховки для: " + card.title);
  }

  private static void cancelAlarm(AlarmManager alarmManager, Context context, long requestCode) {
    Intent intent = new Intent(context, ReminderReceiver.class);
    PendingIntent pi = PendingIntent.getBroadcast(context, (int) requestCode, intent,
        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    alarmManager.cancel(pi);
  }

  private static void setAlarm(Context context, AlarmManager alarmManager, long triggerMillis,
      PendingIntent pendingIntent) {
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

  private static void scheduleBackupWork(Context context, String title, long cardId,
      long triggerMillis) {
    long delayMinutes = (triggerMillis - System.currentTimeMillis()) / (1000 * 60);
    if (delayMinutes < 1)
      delayMinutes = 1;

    Data data = new Data.Builder().putString("title", title).putLong("cardId", cardId).build();
    String uniqueTag = "backup_card_" + cardId;

    OneTimeWorkRequest backupWork = new OneTimeWorkRequest.Builder(ReminderWorker.class)
        .setInitialDelay(delayMinutes, TimeUnit.MINUTES).setInputData(data).addTag(uniqueTag) // <-- ДОБАВЛЯЕМ ТЕГ
        .build();

    WorkManager.getInstance(context).enqueue(backupWork);
  }

  // Ставит вечернюю проверку (на сегодня или завтра, в зависимости от времени)
  public static void scheduleEveningCheck(Context context) {
    AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
    if (alarmManager == null)
      return;

    SettingsManager settings = new SettingsManager(context);
    int hour = settings.getCheckHour();
    int minute = settings.getCheckMinute();

    Calendar cal = Calendar.getInstance();
    cal.set(Calendar.HOUR_OF_DAY, hour);
    cal.set(Calendar.MINUTE, minute);
    cal.set(Calendar.SECOND, 0);

    // Если время уже прошло сегодня, ставим на завтра
    if (cal.getTimeInMillis() <= System.currentTimeMillis()) {
      cal.add(Calendar.DAY_OF_YEAR, 1);
    }

    Intent intent = new Intent(context, EveningCheckReceiver.class);
    PendingIntent pendingIntent = PendingIntent.getBroadcast(context, 12345, intent,
        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      if (alarmManager.canScheduleExactAlarms()) {
        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.getTimeInMillis(),
            pendingIntent);
      } else {
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.getTimeInMillis(),
            pendingIntent);
      }
    } else {
      alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.getTimeInMillis(),
          pendingIntent);
    }
  }

  // Ставит будильники на завтра (на основное время) для просроченных карточек
  public static void scheduleOverdueReminders(Context context, List<Card> overdueCards) {
    AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
    if (alarmManager == null)
      return;

    SettingsManager settings = new SettingsManager(context);
    int notifyHour = settings.getHour();
    int notifyMinute = settings.getMinute();

    Calendar cal = Calendar.getInstance();
    cal.add(Calendar.DAY_OF_YEAR, 1); // На завтра
    cal.set(Calendar.HOUR_OF_DAY, notifyHour);
    cal.set(Calendar.MINUTE, notifyMinute);
    cal.set(Calendar.SECOND, 0);
    long triggerMillis = cal.getTimeInMillis();

    for (Card card : overdueCards) {
      Intent intent = new Intent(context, ReminderReceiver.class);
      intent.putExtra("title", "⏰ ПРОСРОЧЕНО: " + card.title);
      intent.putExtra("cardId", card.id);
      intent.putExtra("daysBefore", 0);

      // Уникальный код, чтобы не перезаписать обычный будильник
      int requestCode = (int) (card.id + 77777);
      PendingIntent pendingIntent = PendingIntent.getBroadcast(context, requestCode, intent,
          PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

      setAlarm(context, alarmManager, triggerMillis, pendingIntent);
    }
  }
}