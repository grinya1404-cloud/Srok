package com.example.srok;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import androidx.core.app.NotificationCompat;

import java.util.List;

public class EveningCheckReceiver extends BroadcastReceiver {

    private static final String CHANNEL_ID = "srok_evening_check";

    @Override
    public void onReceive(Context context, Intent intent) {
        LogManager logManager = new LogManager(context);
        logManager.addLog("Запуск вечерней проверки");

        // 1. Загружаем все карточки
        CardStorage storage = new CardStorage(context);
        List<Card> allCards = storage.loadCards();

        // 2. Ищем просроченные
        List<Card> overdueCards = EventManager.getOverdueCards(allCards);

        if (!overdueCards.isEmpty()) {
            // 3. Показываем сводное уведомление
            showSummaryNotification(context, overdueCards);

            // 4. Ставим будильники на завтра для этих карточек
            ReminderScheduler.scheduleOverdueReminders(context, overdueCards);

            logManager.addLog("Найдено просроченных карточек: " + overdueCards.size());
        } else {
            logManager.addLog("Просроченных карточек нет");
        }

        // 5. Перепланируем вечернюю проверку на завтра
        ReminderScheduler.scheduleEveningCheck(context);
    }

    private void showSummaryNotification(Context context, List<Card> overdueCards) {
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID, "Вечерняя проверка", NotificationManager.IMPORTANCE_DEFAULT);
            manager.createNotificationChannel(channel);
        }

        Intent mainIntent = new Intent(context, MainActivity.class);
        mainIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        PendingIntent pendingIntent = PendingIntent.getActivity(context, 0, mainIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        // Формируем список названий (не более 5 для читаемости)
        StringBuilder sb = new StringBuilder();
        int count = 0;
        for (Card c : overdueCards) {
            if (count >= 5) {
                sb.append("...");
                break;
            }
            if (count > 0) sb.append(", ");
            sb.append(c.title);
            count++;
        }

        String text = "Не отработано: " + sb.toString();

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setContentTitle("Есть просроченные события")
                .setContentText(text)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(text))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true);

        manager.notify(777, builder.build());
    }
}