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

    // Если карточка в "Прошлом" — будильники не нужны
    if (EventManager.isInPast(card)) {
      new LogManager(context).addLog("Будильники не ставятся (карточка в прошлом): " + card.title);
      return;
    }

    // Если стоит галочка "Не напоминать" — ничего не ставим
    if (card.noReminder)
      return;

    LogManager logManager = new LogManager(context);
    logManager.addLog("Установка будильников для: " + card.title);

    SettingsManager settings = new SettingsManager(context);
    int notifyHour = settings.getHour();
    int notifyMinute = settings.getMinute();

    // === 1. БУДИЛЬНИК НА ОТЛОЖКУ (postponedUntil) ===
    if (card.postponedUntil != null && card.postponedUntil.isAfter(LocalDate.now())) {
      Calendar cal = Calendar.getInstance();
      cal.set(card.postponedUntil.getYear(), card.postponedUntil.getMonthValue() - 1,
          card.postponedUntil.getDayOfMonth(), notifyHour, notifyMinute, 0);
      long triggerMillis = cal.getTimeInMillis();

      Intent intent = new Intent(context, ReminderReceiver.class);
      intent.putExtra("title", card.title);
      intent.putExtra("cardId", card.id);
      intent.putExtra("daysBefore", 0);
      intent.putExtra("type", "POSTPONED");
      intent.putExtra("expiryDate", card.expiryDate.toString());

      int requestCode = (int) (card.id + 99999);
      PendingIntent pendingIntent = PendingIntent.getBroadcast(context, requestCode, intent,
          PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

      logManager.addLog(
          "Установлен будильник на " + card.postponedUntil + " (отложка) для " + card.title);
      setAlarm(context, alarmManager, triggerMillis, pendingIntent);
      scheduleBackupWork(context, card.title, card.id, triggerMillis);
    }

    // === 2. БУДИЛЬНИК НА САМ СРОК ИСТЕЧЕНИЯ (expiryDate) ===
    LocalDate expiryDate = card.expiryDate;
    if (!expiryDate.isBefore(LocalDate.now())) {
      // Проверяем, не отработан ли уже срок
      if (card.dismissedEvents != null && card.dismissedEvents.contains(expiryDate)) {
        logManager.addLog("Срок уже отработан, будильник не ставим: " + card.title);
      } else {
        Calendar cal = Calendar.getInstance();
        cal.set(expiryDate.getYear(), expiryDate.getMonthValue() - 1, expiryDate.getDayOfMonth(),
            notifyHour, notifyMinute, 0);
        long triggerMillis = cal.getTimeInMillis();

        Intent intent = new Intent(context, ReminderReceiver.class);
        intent.putExtra("title", card.title);
        intent.putExtra("cardId", card.id);
        intent.putExtra("daysBefore", 0);
        intent.putExtra("type", "EXPIRY");
        intent.putExtra("expiryDate", card.expiryDate.toString());

        int requestCode = (int) (card.id + 88888);
        PendingIntent pendingIntent = PendingIntent.getBroadcast(context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        logManager
            .addLog("Установлен будильник на " + expiryDate + " (сам срок) для " + card.title);
        setAlarm(context, alarmManager, triggerMillis, pendingIntent);
        scheduleBackupWork(context, card.title, card.id, triggerMillis);
      }
    }

    // === 3. БУДИЛЬНИКИ НА НАПОМИНАНИЯ (remindDays) ===
    List<Integer> reminders = card.remindDays;
    if (reminders == null || reminders.isEmpty())
      return;

    LocalDate today = LocalDate.now();

    for (int daysBefore : reminders) {
      LocalDate triggerDate = card.expiryDate.minusDays(daysBefore);

      // ПРОПУСКАЕМ ОТРАБОТАННЫЕ НАПОМИНАНИЯ
      if (card.dismissedEvents != null && card.dismissedEvents.contains(triggerDate)) {
        logManager.addLog(
            "Напоминание за " + daysBefore + " дн. уже отработано, пропускаем: " + card.title);
        continue;
      }

      // ... остальная логика (в прошлом / в будущем) ...

      // --- 3a. Напоминание в прошлом (ставим на завтра) ---
      if (triggerDate.isBefore(today)) {
        if (card.expiryDate.isBefore(today))
          continue;

        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_YEAR, 1);
        cal.set(Calendar.HOUR_OF_DAY, notifyHour);
        cal.set(Calendar.MINUTE, notifyMinute);
        cal.set(Calendar.SECOND, 0);
        long triggerMillis = cal.getTimeInMillis();

        Intent intent = new Intent(context, ReminderReceiver.class);
        intent.putExtra("title", card.title);
        intent.putExtra("cardId", card.id);
        intent.putExtra("daysBefore", daysBefore);
        intent.putExtra("type", "REMINDER");
        intent.putExtra("expiryDate", card.expiryDate.toString());

        int requestCode = (int) (card.id + daysBefore);
        PendingIntent pendingIntent = PendingIntent.getBroadcast(context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        logManager.addLog(
            "Установлен будильник на завтра (напом. за " + daysBefore + " дн.) для " + card.title);
        setAlarm(context, alarmManager, triggerMillis, pendingIntent);
        scheduleBackupWork(context, card.title, card.id, triggerMillis);
        continue;
      }

      // --- 3b. Нормальная ситуация: дата напоминания в будущем ---
      Calendar cal = Calendar.getInstance();
      cal.set(triggerDate.getYear(), triggerDate.getMonthValue() - 1, triggerDate.getDayOfMonth(),
          notifyHour, notifyMinute, 0);
      long triggerMillis = cal.getTimeInMillis();

      Intent intent = new Intent(context, ReminderReceiver.class);
      intent.putExtra("title", card.title);
      intent.putExtra("cardId", card.id);
      intent.putExtra("daysBefore", daysBefore);
      intent.putExtra("type", "REMINDER");
      intent.putExtra("expiryDate", card.expiryDate.toString());

      int requestCode = (int) (card.id + daysBefore);
      PendingIntent pendingIntent = PendingIntent.getBroadcast(context, requestCode, intent,
          PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

      logManager.addLog("Установлен будильник на " + triggerDate + " (напом. за " + daysBefore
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
    cal.add(Calendar.DAY_OF_YEAR, 1);
    cal.set(Calendar.HOUR_OF_DAY, notifyHour);
    cal.set(Calendar.MINUTE, notifyMinute);
    cal.set(Calendar.SECOND, 0);
    long triggerMillis = cal.getTimeInMillis();

    for (Card card : overdueCards) {
      Intent intent = new Intent(context, ReminderReceiver.class);
      intent.putExtra("title", "⏰ ПРОСРОЧЕНО: " + card.title);
      intent.putExtra("cardId", card.id);
      intent.putExtra("daysBefore", 0);
      intent.putExtra("type", "OVERDUE");
      intent.putExtra("expiryDate", card.expiryDate.toString());

      int requestCode = (int) (card.id + 77777);
      PendingIntent pendingIntent = PendingIntent.getBroadcast(context, requestCode, intent,
          PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

      setAlarm(context, alarmManager, triggerMillis, pendingIntent);
    }
  }
}