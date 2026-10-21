package com.example.srok.utils;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public class StatusUtils {

    public enum Status { RED, YELLOW, GREEN }

    /** Правило: <=7 дней — красный, <=90 — жёлтый, иначе зелёный. */
    public static Status getStatus(LocalDate expiry) {
        long days = ChronoUnit.DAYS.between(LocalDate.now(), expiry);
        if (days <= 7) return Status.RED;
        if (days <= 90) return Status.YELLOW;
        return Status.GREEN;
    }

    /** "Через 4 дня", "Сегодня", "Просрочено на 2 дня" */
    public static String getHumanDate(LocalDate expiry) {
        long days = ChronoUnit.DAYS.between(LocalDate.now(), expiry);
        if (days < 0) return "Просрочено на " + Math.abs(days) + " дн.";
        if (days == 0) return "Истекает сегодня";
        if (days == 1) return "Через 1 день";
        if (days < 30) return "Через " + days + " дн.";
        long months = days / 30;
        if (months < 12) return "Через " + months + " мес.";
        return "Через " + (months / 12) + " г.";
    }
}