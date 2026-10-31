package com.example.srok;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public class StatusUtils {

    public enum Status { RED, YELLOW, GREEN }

    // Пороги для светофора (теперь передаются из настроек)
    public static Status getStatus(LocalDate expiry, int redDays, int yellowDays) {
        long days = ChronoUnit.DAYS.between(LocalDate.now(), expiry);
        if (days <= redDays) return Status.RED;
        if (days <= yellowDays) return Status.YELLOW;
        return Status.GREEN;
    }

    // Красивый текст для даты (Годы + Месяцы + Дни)
    public static String getHumanDate(LocalDate expiry) {
        LocalDate today = LocalDate.now();
        long days = ChronoUnit.DAYS.between(today, expiry);

        // 1. Просрочка
        if (days < 0) return "Просрочено на " + Math.abs(days) + " дн.";
        if (days == 0) return "Истекает сегодня";
        if (days == 1) return "Через 1 день";

        // 2. Дни (до 30)
        if (days < 30) return "Через " + days + " дн.";

        // 3. Месяцы (до 365 дней)
        if (days < 365) {
            long months = days / 30;
            long remainingDays = days % 30;
            String result = "Через " + months + " мес.";
            if (remainingDays > 0) {
                result += " " + remainingDays + " дн.";
            }
            return result;
        }

        // 4. Годы (365 дней и больше)
        long years = days / 365;
        long remainingAfterYears = days % 365;
        long months = remainingAfterYears / 30;
        long remainingDays = remainingAfterYears % 30;

        StringBuilder sb = new StringBuilder("Через " + years + " г.");
        
        if (months > 0) sb.append(" ").append(months).append(" мес.");
        if (remainingDays > 0) sb.append(" ").append(remainingDays).append(" дн.");
        
        return sb.toString();
    }
}