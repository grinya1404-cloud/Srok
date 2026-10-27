package com.example.srok;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public class StatusUtils {

    public enum Status { RED, YELLOW, GREEN }

    public static Status getStatus(LocalDate expiry, int redDays, int yellowDays) {
        long days = ChronoUnit.DAYS.between(LocalDate.now(), expiry);
        if (days <= redDays) return Status.RED;
        if (days <= yellowDays) return Status.YELLOW;
        return Status.GREEN;
    }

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