package com.example.srok;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public class NotificationTextHelper {

    /**
     * Формирует текст уведомления на основе типа события и даты срока.
     *
     * @param type       Тип события: "EXPIRY", "REMINDER", "POSTPONED", "OVERDUE"
     * @param expiryDate Дата истечения срока (основная дата)
     * @param daysBefore За сколько дней (для напоминаний), 0 для срока
     * @return Готовый текст для уведомления
     */
    public static String getText(String type, LocalDate expiryDate, int daysBefore) {
        LocalDate today = LocalDate.now();
        long daysUntilExpiry = ChronoUnit.DAYS.between(today, expiryDate);

        // 1. Просроченное событие (принудительно, когда мы явно передали OVERDUE)
        if ("OVERDUE".equals(type)) {
            return "⏰ ПРОСРОЧЕНО: событие не отработано";
        }

        // 2. Отложка (напомнить сегодня/завтра)
        if ("POSTPONED".equals(type)) {
            if (daysUntilExpiry == 0) return "Напоминание: срок истекает сегодня";
            if (daysUntilExpiry == 1) return "Напоминание: срок истекает завтра";
            return "Напоминание: до срока осталось " + daysUntilExpiry + " дн.";
        }

        // 3. Сам срок истечения
        if ("EXPIRY".equals(type)) {
            if (daysUntilExpiry < 0) return "Просрочено на " + Math.abs(daysUntilExpiry) + " дн.";
            if (daysUntilExpiry == 0) return "Срок истекает сегодня";
            if (daysUntilExpiry == 1) return "Срок истекает завтра";
            return "До истечения срока: " + daysUntilExpiry + " дн.";
        }

        // 4. Напоминание (за N дней)
        if ("REMINDER".equals(type)) {
            if (daysUntilExpiry < 0) {
                // Срок уже прошел, но напоминание осталось
                return "Напоминание просрочено на " + Math.abs(daysUntilExpiry) + " дн.";
            }
            if (daysUntilExpiry == 0) return "Напоминание: срок истекает сегодня";
            if (daysUntilExpiry == 1) return "Напоминание: срок истекает завтра";
            return "Напоминание: до срока осталось " + daysUntilExpiry + " дн.";
        }

        return "Напоминание о сроке";
    }
}