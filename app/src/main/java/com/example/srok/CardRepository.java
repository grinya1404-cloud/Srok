package com.example.srok;

import android.content.Context;

import java.io.File;
import java.util.List;

public class CardRepository {

    private final CardStorage storage;
    private final Context context;

    public CardRepository(Context context) {
        this.context = context;
        this.storage = new CardStorage(context);
    }

    // Обновление карточки (замена старой на новую)
    public void updateCard(Card oldCard, Card updatedCard) {
        // 1. Отменяем старые будильники
        ReminderScheduler.cancelAll(context, oldCard);

        // 2. Ставим новые будильники (если не отключено)
        if (!updatedCard.noReminder && !EventManager.isInPast(updatedCard)) {
            ReminderScheduler.scheduleAll(context, updatedCard);
        }
    }

    // Удаление карточки (с фото и будильниками)
    public void deleteCard(Card card) {
        // 1. Отменяем будильники
        ReminderScheduler.cancelAll(context, card);

        // 2. Удаляем фото
        if (card.photoPaths != null) {
            for (String path : card.photoPaths) {
                File f = new File(path);
                if (f.exists()) f.delete();
            }
        }
    }

    // Сохранение списка карточек
    public void saveAll(List<Card> cards) {
        storage.saveCards(cards);
    }

    // Загрузка списка карточек
    public List<Card> loadAll() {
        return storage.loadCards();
    }
}