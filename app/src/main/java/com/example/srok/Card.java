package com.example.srok;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class Card {
  public long id;
  public String title;
  public String typeId; // <-- Вместо CardType. Теперь храним строку ("warranty", "custom_123")
  public LocalDate expiryDate;
  public String note;
  public List<String> photoPaths;
  public String customData; // <-- Для будущих особых полей (пока null)
  public boolean noReminder = false; // По умолчанию false (напоминать)

  // список за сколько дней напоминать (например, [30, 7])
  public List<Integer> remindDays;
  public List<LocalDate> dismissedEvents = new ArrayList<>(); // Даты, которые пользователь отработал (нажал "ОК")
  public LocalDate postponedUntil = null; // До какой даты отложено событие (кнопка "На завтра")

  public Card(long id, String title, String typeId, LocalDate expiryDate, String note,
      List<String> photoPaths) {
    this.id = id;
    this.title = title;
    this.typeId = typeId;
    this.expiryDate = expiryDate;
    this.note = note;
    this.photoPaths = photoPaths != null ? photoPaths : new ArrayList<>();
    this.customData = null;
    this.remindDays = new ArrayList<>(); // <-- ВАЖНО: всегда создаем пустой список
  }
}