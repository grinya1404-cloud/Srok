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

    // Если есть отложка на будущее — карточка точно в будущем
    if (card.postponedUntil != null && card.postponedUntil.isAfter(today)) {
      return false;
    }

    if (card.noReminder) {
      return card.expiryDate.isBefore(today);
    }

    List<CardEvent> events = getAllEvents(card);
    if (events.isEmpty())
      return true;

    for (CardEvent e : events) {
      if (!e.isDismissed) { // Если событие не отработано — карточка в будущем
        return false;
      }
    }
    return true;
  }

  // Возвращает "главное" событие для подписи (самое близкое/просроченное)
  public static CardEvent getMainEvent(Card card) {
    LocalDate today = LocalDate.now();

    // Если есть отложка
    if (card.postponedUntil != null && card.postponedUntil.isAfter(today)) {
      return new CardEvent(card.postponedUntil, "POSTPONED", 0);
    }

    CardEvent overdueEvent = null; // Самое просроченное
    CardEvent futureEvent = null; // Самое близкое будущее

    for (CardEvent e : getAllEvents(card)) {
      if (e.isDismissed)
        continue; // Пропускаем отработанные

      if (e.date.isBefore(today)) {
        // Событие в прошлом (просрочено) — ищем самое раннее
        if (overdueEvent == null || e.date.isBefore(overdueEvent.date)) {
          overdueEvent = e;
        }
      } else if (e.date.isAfter(today)) {
        // Событие в будущем — ищем самое близкое
        if (futureEvent == null || e.date.isBefore(futureEvent.date)) {
          futureEvent = e;
        }
      } else {
        // Событие сегодня — имеет приоритет над будущими, но не над просроченными
        if (overdueEvent == null) {
          futureEvent = e; // Сегодняшнее считаем как "будущее" для приоритета
        }
      }
    }

    // Приоритет: просроченное > сегодня/будущее
    if (overdueEvent != null)
      return overdueEvent;
    return futureEvent; // Может быть null, если все отработаны
  }

  // Возвращает текст для подписи на карточке
  public static String getStatusText(Card card) {
    LocalDate today = LocalDate.now();

    // Если есть отложка
    if (card.postponedUntil != null && card.postponedUntil.isAfter(today)) {
      long daysUntil = ChronoUnit.DAYS.between(today, card.postponedUntil);
      if (daysUntil == 1)
        return "Напомнить завтра";
      return "Напомнить через " + daysUntil + " дн.";
    }

    CardEvent mainEvent = getMainEvent(card);

    if (mainEvent == null) {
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

  // Проверяет, есть ли у карточки событие, которое уже наступило, но не отработано
  public static boolean hasFiredButNotDismissed(Card card) {
    LocalDate today = LocalDate.now();

    // Если карточка в "Прошлом" — она уже не требует внимания
    if (isInPast(card))
      return false;

    // Проходим по всем событиям
    for (CardEvent e : getAllEvents(card)) {
      // Событие наступило (сегодня или раньше) И не отработано И не отложено
      if (!e.date.isAfter(today) && !e.isDismissed && !e.isPostponed) {
        return true;
      }
    }
    return false;
  }

  // Возвращает список карточек, у которых есть просроченные (сработавшие) события
  public static List<Card> getOverdueCards(List<Card> allCards) {
    List<Card> overdue = new ArrayList<>();
    for (Card c : allCards) {
      if (hasFiredButNotDismissed(c)) {
        overdue.add(c);
      }
    }
    return overdue;
  }
}