package com.example.srok;

import android.content.Intent;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class CardIntentHelper {

    // Кладем карточку в Intent
    public static void putCard(Intent intent, Card card) {
        intent.putExtra("id", card.id);
        intent.putExtra("title", card.title);
        intent.putExtra("typeId", card.typeId);
        intent.putExtra("date", card.expiryDate != null ? card.expiryDate.toString() : null);
        intent.putExtra("note", card.note);
        intent.putExtra("noReminder", card.noReminder);
        
        // photoPaths
        if (card.photoPaths != null) {
            intent.putStringArrayListExtra("photoPaths", new ArrayList<>(card.photoPaths));
        }
        
        // remindDays
        if (card.remindDays != null) {
            intent.putIntegerArrayListExtra("remindDays", new ArrayList<>(card.remindDays));
        }
        
        // dismissedEvents
        if (card.dismissedEvents != null) {
            ArrayList<String> dismissed = new ArrayList<>();
            for (LocalDate d : card.dismissedEvents) dismissed.add(d.toString());
            intent.putStringArrayListExtra("dismissedEvents", dismissed);
        }
        
        // postponedUntil
        if (card.postponedUntil != null) {
            intent.putExtra("postponedUntil", card.postponedUntil.toString());
        }
    }

    // Достаем карточку из Intent
    public static Card getCard(Intent intent) {
        long id = intent.getLongExtra("id", 0);
        String title = intent.getStringExtra("title");
        String typeId = intent.getStringExtra("typeId");
        String dateStr = intent.getStringExtra("date");
        String note = intent.getStringExtra("note");
        boolean noReminder = intent.getBooleanExtra("noReminder", false);

        if (title == null || dateStr == null) return null;

        ArrayList<String> photoPaths = intent.getStringArrayListExtra("photoPaths");
        Card card = new Card(id, title, typeId, LocalDate.parse(dateStr), note, photoPaths);
        card.noReminder = noReminder;

        ArrayList<Integer> remindDays = intent.getIntegerArrayListExtra("remindDays");
        if (remindDays != null) card.remindDays = remindDays;

        ArrayList<String> dismissedStrings = intent.getStringArrayListExtra("dismissedEvents");
        if (dismissedStrings != null) {
            card.dismissedEvents = new ArrayList<>();
            for (String s : dismissedStrings) card.dismissedEvents.add(LocalDate.parse(s));
        }

        String postponedStr = intent.getStringExtra("postponedUntil");
        if (postponedStr != null) card.postponedUntil = LocalDate.parse(postponedStr);

        return card;
    }
}