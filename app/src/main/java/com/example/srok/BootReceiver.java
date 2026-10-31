package com.example.srok;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import java.util.List;

public class BootReceiver extends BroadcastReceiver {
  @Override
  public void onReceive(Context context, Intent intent) {
    if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
      // ВРЕМЕННО: показать сообщение, что ресивер сработал
      android.widget.Toast
          .makeText(context, "BootReceiver: восстанавливаю...", android.widget.Toast.LENGTH_LONG)
          .show();
      Log.d("BootReceiver", "Телефон включен. Восстанавливаем будильники...");

      CardStorage storage = new CardStorage(context);
      List<Card> allCards = storage.loadCards();

      if (allCards != null) {
        for (Card card : allCards) {
          // Ставим будильники только если не стоит галочка "Не напоминать"
          if (!card.noReminder) {
            ReminderScheduler.scheduleAll(context, card);
          }
        }
      }
      Log.d("BootReceiver", "Восстановлено карточек: " + (allCards != null ? allCards.size() : 0));
    }
  }
}