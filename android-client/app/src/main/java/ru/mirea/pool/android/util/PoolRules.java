package ru.mirea.pool.android.util;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

public final class PoolRules {
    public static final String PASSWORD_HINT = "От 8 символов, минимум одна буква и цифра, до 72 байт UTF-8";
    public static final List<String> STATUSES = java.util.Arrays.asList("PLANNED", "IN_PROGRESS", "COMPLETED", "CANCELLED");

    private PoolRules() {}

    public static boolean validPassword(String value) {
        return value != null && value.length() >= 8 && value.getBytes(StandardCharsets.UTF_8).length <= 72
                && value.codePoints().anyMatch(Character::isLetter) && value.codePoints().anyMatch(Character::isDigit);
    }

    public static boolean validDate(String value) {
        try {
            LocalDate.parse(value);
            return true;
        } catch (DateTimeParseException error) { return false; }
    }

    public static boolean validTime(String value) {
        try {
            LocalTime.parse(value);
            return true;
        } catch (DateTimeParseException error) { return false; }
    }

    public static boolean validDuration(int minutes) { return minutes >= 30 && minutes <= 180; }

    public static String optional(String value) { return value.trim().isEmpty() ? null : value; }

    public static List<String> statusLabels() {
        List<String> labels = new ArrayList<>();
        for (String code : STATUSES) labels.add(display(code));
        return labels;
    }

    public static String display(String code) {
        return switch (code) {
            case "PLANNED" -> "Запланировано";
            case "IN_PROGRESS" -> "В процессе";
            case "COMPLETED" -> "Завершено";
            case "CANCELLED" -> "Отменено";
            case "STANDARD" -> "Стандартный";
            case "ELEVATED" -> "Повышенный";
            case "HIGH" -> "Высокий";
            default -> code;
        };
    }
}
