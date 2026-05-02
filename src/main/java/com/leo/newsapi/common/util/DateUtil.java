package com.leo.newsapi.common.util;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

public class DateUtil {

    private static final String[] WEEKDAYS = {"월", "화", "수", "목", "금", "토", "일"};

    public static String formatKoreanDate(String dateString) {
        try {
            LocalDateTime ldt = tryParse(dateString);
            if (ldt == null) {
                return dateString;
            }

            String weekday = WEEKDAYS[ldt.getDayOfWeek().ordinal()];
            return String.format("%d년 %d월 %d일 (%s) %02d:%02d",
                    ldt.getYear(), ldt.getMonthValue(), ldt.getDayOfMonth(),
                    weekday, ldt.getHour(), ldt.getMinute());
        } catch (Exception e) {
            return dateString;
        }
    }

    private static LocalDateTime tryParse(String dateString) {
        try {
            return ZonedDateTime.parse(dateString, DateTimeFormatter.RFC_1123_DATE_TIME).toLocalDateTime();
        } catch (DateTimeParseException ignored) {}

        try {
            return ZonedDateTime.parse(dateString).toLocalDateTime();
        } catch (DateTimeParseException ignored) {}

        try {
            return OffsetDateTime.parse(dateString).toLocalDateTime();
        } catch (DateTimeParseException ignored) {}

        try {
            return LocalDateTime.parse(dateString);
        } catch (DateTimeParseException ignored) {}

        try {
            return LocalDateTime.parse(dateString, DateTimeFormatter.ISO_DATE_TIME);
        } catch (DateTimeParseException ignored) {}

        return null;
    }
}
