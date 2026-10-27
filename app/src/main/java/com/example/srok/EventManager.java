package com.example.srok;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

public class EventManager {

  // Внутренний класс для описания события
  public static class CardEvent {
    public LocalDate date; // Когда наступает
    public String type; // "EXPIRY" (срок) или "REMINDER" (напоминание)
    public int daysBefore; // Для напоминаний (30, 7 и т.д.)
    public boolean isDismissed; // Отработано ли пользователем
    public boolean isPostponed; // Отложено ли на завтра

    public CardEvent(LocalDate date, String type, int daysBefore) {
      this.date = date;
      this.type = type;
      this.daysBefore = daysBefore;
    }
  }

  // Возвращает все события карточки (срок + напоминания)
  public static List<CardEvent> getAllEvents(Card card) {
    List<CardEvent> events = new ArrayList<>();
    LocalDate today = LocalDate.now();

    // 1. Событие "Срок истечения" (если не стоит галка "Не напоминать")
    if (!card.noReminder) {
      CardEvent expiryEvent = new CardEvent(card.expiryDate, "EXPIRY", 0);
      expiryEvent.isDismissed = card.dismissedEvents != null
          && card.dismissedEvents.contains(card.expiryDate);
      expiryEvent.isPostponed = card.postponedUntil != null && card.postponedUntil.isAfter(today);
      events.add(expiryEvent);
    }

    // 2. События "Напоминания"
    if (card.remindDays != null) {
      for (int days : card.remindDays) {
        LocalDate reminderDate = card.expiryDate.minusDays(days);
        CardEvent reminderEvent = new CardEvent(reminderDate, "REMINDER", days);
        reminderEvent.isDismissed = card.dismissedEvents != null
            && card.dismissedEvents.contains(reminderDate);
        reminderEvent.isPostponed = card.postponedUntil != null
            && card.postponedUntil.isAfter(today);
        events.add(reminderEvent);
      }
    }
    return events;
  }

  // Возвращает true, если карточка должна быть в "Прошлом"
  public static boolean isInPast(Card card) {
    LocalDate today = LocalDate.now();

    // Если карточка с "Не напоминать" — она уходит в прошлое только после дня истечения
    if (card.noReminder) {
      return card.expiryDate.isBefore(today);
    }

    List<CardEvent> events = getAllEvents(card);

    // Если событий нет вообще (не должно быть, но на всякий случай) — в прошлое
    if (events.isEmpty())
      return true;

    // Проходим по всем событиям
    for (CardEvent e : events) {
      // Если событие НЕ отработано и НЕ отложено
      if (!e.isDismissed && !e.isPostponed) {
        // Если событие ещё не наступило ИЛИ наступило сегодня -> карточка в будущем
        if (!e.date.isBefore(today)) {
          return false;
        }
        // Если событие просрочено, но не отработано -> карточка в будущем (нужно внимание)
        return false;
      }
    }

    // Все события либо отработаны, либо отложены -> карточка в прошлом
    return true;
  }

  // Возвращает "главное" событие для подписи (самое близкое/просроченное)
  public static CardEvent getMainEvent(Card card) {
    LocalDate today = LocalDate.now();
    CardEvent mainEvent = null;
    long minDays = Long.MAX_VALUE;

    for (CardEvent e : getAllEvents(card)) {
      if (e.isDismissed || e.isPostponed)
        continue; // Пропускаем отработанные/отложенные

      // Считаем, насколько событие близко к сегодня (может быть отрицательным, если просрочено)
      long daysDiff = ChronoUnit.DAYS.between(today, e.date);

      // Если событие в будущем или просрочено — берем то, что ближе к нулю (или самое просроченное)
      if (Math.abs(daysDiff) < Math.abs(minDays)) {
        minDays = daysDiff;
        mainEvent = e;
      }
    }
    return mainEvent; // Может быть null, если все события отработаны/отложены
  }

  // Возвращает текст для подписи на карточке
  public static String getStatusText(Card card) {
    LocalDate today = LocalDate.now();
    CardEvent mainEvent = getMainEvent(card);

    if (mainEvent == null) {
      // Все события отработаны или отложены
      if (card.noReminder) {
        return "Без напоминаний";
      }
      return "Все события отработаны";
    }

    long daysDiff = ChronoUnit.DAYS.between(today, mainEvent.date);

    if (mainEvent.type.equals("EXPIRY")) {
      if (daysDiff < 0)
        return "Просрочено на " + Math.abs(daysDiff) + " дн.";
      if (daysDiff == 0)
        return "Истекает сегодня";
      if (daysDiff == 1)
        return "Через 1 день";
      return "Через " + daysDiff + " дн.";
    } else {
      // Напоминание
      if (daysDiff < 0)
        return "Напоминание: " + Math.abs(daysDiff) + " дн. назад";
      if (daysDiff == 0)
        return "Напоминание сегодня";
      if (daysDiff == 1)
        return "Напоминание через 1 день";
      return "Напоминание через " + daysDiff + " дн.";
    }
  }

  // Отработать событие (пользователь нажал "ОК")
  public static void dismissEvent(Card card, LocalDate eventDate) {
    if (card.dismissedEvents == null) {
      card.dismissedEvents = new ArrayList<>();
    }
    // Добавляем дату события в список отработанных
    if (!card.dismissedEvents.contains(eventDate)) {
      card.dismissedEvents.add(eventDate);
    }

    // Если это было последнее активное событие, сбрасываем отложку
    card.postponedUntil = null;
  }

  // Отложить событие до завтра
  public static void postponeEvent(Card card) {
    card.postponedUntil = LocalDate.now().plusDays(1);
  }
}