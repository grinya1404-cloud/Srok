package com.example.srok;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import androidx.activity.contextaware.ContextAware;
import java.time.LocalDate;
import java.util.Calendar;
import java.util.List;
import java.util.ArrayList;

import androidx.work.Data;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;
import java.util.concurrent.TimeUnit;

public class ReminderScheduler {

  public static void scheduleAll(Context context, Card card) {
    AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
    if (alarmManager == null)
      return;

    // Если карточка в "Прошлом" — будильники не нужны
    if (EventManager.isInPast(card)) {
      LogManager logManager = new LogManager(context);
      logManager.addLog("Будильники не ставятся (карточка в прошлом): " + card.title);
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

      Intent intent = new Intent(context, ReminderReceiver.class);
      intent.putExtra("title", card.title);
      intent.putExtra("cardId", card.id);
      intent.putExtra("daysBefore", 0); // 0 = "Напоминание на сегодня"

      int requestCode = (int) (card.id + 99999); // Уникальный код для отложки
      PendingIntent pendingIntent = PendingIntent.getBroadcast(context, requestCode, intent,
          PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

      logManager.addLog(
          "Установлен будильник на " + card.postponedUntil + " (отложка) для " + card.title);
      setAlarm(context, alarmManager, cal.getTimeInMillis(), pendingIntent);
      scheduleBackupWork(context, card.title, card.id, cal.getTimeInMillis());
    }

    // === 2. БУДИЛЬНИК НА САМ СРОК ИСТЕЧЕНИЯ (expiryDate) ===
    LocalDate expiryDate = card.expiryDate;
    if (!expiryDate.isBefore(LocalDate.now())) {
      Calendar cal = Calendar.getInstance();
      cal.set(expiryDate.getYear(), expiryDate.getMonthValue() - 1, expiryDate.getDayOfMonth(), notifyHour,
          notifyMinute, 0);

      Intent intent = new Intent(context, ReminderReceiver.class);
      intent.putExtra("title", card.title);
      intent.putExtra("cardId", card.id);
      intent.putExtra("daysBefore", 0); // 0 = "Срок истекает сегодня"

      int requestCode = (int) (card.id + 88888); // Уникальный код для срока
      PendingIntent pendingIntent = PendingIntent.getBroadcast(context, requestCode, intent,
          PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

      logManager.addLog("Установлен будильник на " + expiryDate + " (сам срок) для " + card.title);
      setAlarm(context, alarmManager, cal.getTimeInMillis(), pendingIntent);
      scheduleBackupWork(context, card.title, card.id, cal.getTimeInMillis());
    }

    // === 3. БУДИЛЬНИКИ НА НАПОМИНАНИЯ (remindDays) ===
    List<Integer> reminders = card.remindDays;
    if (reminders == null || reminders.isEmpty()) {
      return; // Если нет напоминаний, дальше идти не нужно
    }

    LocalDate today = LocalDate.now();

    for (int daysBefore : reminders) {
      LocalDate triggerDate = card.expiryDate.minusDays(daysBefore);

      // Если дата напоминания в прошлом, но срок еще не наступил
      if (triggerDate.isBefore(today)) {
        if (card.expiryDate.isBefore(today))
          continue;

        // Ставим на завтра в 10:00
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

        int requestCode = (int) (card.id + daysBefore);
        PendingIntent pendingIntent = PendingIntent.getBroadcast(context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        logManager.addLog(
            "Установлен будильник на " + triggerDate + " (напом. в прошлом) для " + card.title);
        setAlarm(context, alarmManager, triggerMillis, pendingIntent);
        scheduleBackupWork(context, card.title, card.id, cal.getTimeInMillis());
        continue;
      }

      // Нормальная ситуация: дата напоминания в будущем
      Calendar cal = Calendar.getInstance();
      cal.set(triggerDate.getYear(), triggerDate.getMonthValue() - 1, triggerDate.getDayOfMonth(),
          notifyHour, notifyMinute, 0);
      long triggerMillis = cal.getTimeInMillis();

      Intent intent = new Intent(context, ReminderReceiver.class);
      intent.putExtra("title", card.title);
      intent.putExtra("cardId", card.id);
      intent.putExtra("daysBefore", daysBefore);

      int requestCode = (int) (card.id + daysBefore);
      PendingIntent pendingIntent = PendingIntent.getBroadcast(context, requestCode, intent,
          PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

      logManager.addLog(
          "Установлен будильник на " + triggerDate + " (напом. в будущем) для " + card.title);
      setAlarm(context, alarmManager, triggerMillis, pendingIntent);
      scheduleBackupWork(context, card.title, card.id, cal.getTimeInMillis());
    }
  }

  // Вспомогательный метод для установки будильника с проверкой разрешений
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

  // Вспомогательный метод: ставит страховочный WorkManager
  private static void scheduleBackupWork(Context context, String title, long cardId,
      long triggerMillis) {
    // Считаем, сколько минут осталось до срабатывания (WorkManager работает от текущего момента)
    long delayMinutes = (triggerMillis - System.currentTimeMillis()) / (1000 * 60);

    // Если время уже прошло или меньше 1 минуты — не ставим (или ставим на 1 минуту)
    if (delayMinutes < 1)
      delayMinutes = 1;

    Data data = new Data.Builder().putString("title", title).putLong("cardId", cardId).build();

    OneTimeWorkRequest backupWork = new OneTimeWorkRequest.Builder(ReminderWorker.class)
        .setInitialDelay(delayMinutes, TimeUnit.MINUTES).setInputData(data).build();

    WorkManager.getInstance(context).enqueue(backupWork);
  }

  // Отмена всех будильников для карточки (при удалении или изменении)
  public static void cancelAll(Context context, Card card) {
    AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
    if (alarmManager == null)
      return;

    LogManager logManager = new LogManager(context);

    // 1. Отменяем будильник на отложку
    Intent postponedIntent = new Intent(context, ReminderReceiver.class);
    PendingIntent postponedPi = PendingIntent.getBroadcast(context, (int) (card.id + 99999),
        postponedIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    alarmManager.cancel(postponedPi);
    logManager.addLog("Отменен будильник (отложка) для: " + card.title);

    // 2. Отменяем будильник на срок
    Intent expiryIntent = new Intent(context, ReminderReceiver.class);
    PendingIntent expiryPi = PendingIntent.getBroadcast(context, (int) (card.id + 88888),
        expiryIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    alarmManager.cancel(expiryPi);
    logManager.addLog("Отменен будильник (срок) для: " + card.title);

    // 3. Отменяем будильники на напоминания
    if (card.remindDays != null) {
      for (int daysBefore : card.remindDays) {
        Intent intent = new Intent(context, ReminderReceiver.class);
        PendingIntent pi = PendingIntent.getBroadcast(context, (int) (card.id + daysBefore), intent,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        alarmManager.cancel(pi);
        logManager
            .addLog("Отменен будильник (напоминание за " + daysBefore + " дн.) для: " + card.title);
      }
    }
  }
}