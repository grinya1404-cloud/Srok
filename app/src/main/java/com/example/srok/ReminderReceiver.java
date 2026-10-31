package com.example.srok;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.content.SharedPreferences;
import java.time.LocalDate;

import androidx.core.app.NotificationCompat;

public class ReminderReceiver extends BroadcastReceiver {

  private static final String CHANNEL_ID = "srok_reminders";

  @Override
  public void onReceive(Context context, Intent intent) {
    String title = intent.getStringExtra("title");
    long cardId = intent.getLongExtra("cardId", 0);
    int daysBefore = intent.getIntExtra("daysBefore", 0);

    // Создаем канал уведомлений (для Android 8+)
    NotificationManager manager = (NotificationManager) context
        .getSystemService(Context.NOTIFICATION_SERVICE);
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      NotificationChannel channel = new NotificationChannel(CHANNEL_ID, "Напоминания о сроках",
          NotificationManager.IMPORTANCE_HIGH);
      manager.createNotificationChannel(channel);
    }

    // При клике на уведомление открываем DetailActivity
    Intent detailIntent = new Intent(context, DetailActivity.class);
    detailIntent.putExtra("id", cardId);
    // ВАЖНО: здесь мы не передаем все данные карточки, только ID.
    // DetailActivity должен уметь загружать карточку по ID (пока это не так, уведомление откроет пустой экран).
    // Для MVP можно просто открыть MainActivity:
    Intent mainIntent = new Intent(context, MainActivity.class);
    mainIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
    PendingIntent pendingIntent = PendingIntent.getActivity(context, (int) cardId, mainIntent,
        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

    String text = daysBefore == 0 ? "Срок истекает сегодня!"
        : "До истечения срока осталось " + daysBefore + " дн.";

    NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(title).setContentText(text)
        .setPriority(NotificationCompat.PRIORITY_HIGH).setContentIntent(pendingIntent)
        .setAutoCancel(true);

    manager.notify((int) cardId, builder.build());
    SharedPreferences prefs = context.getSharedPreferences("srok_shown_notifications",
        Context.MODE_PRIVATE);
    prefs.edit().putString("last_shown_" + cardId, LocalDate.now().toString()).apply();
  }
}