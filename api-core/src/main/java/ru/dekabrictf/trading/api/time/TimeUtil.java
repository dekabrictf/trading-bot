package ru.dekabrictf.trading.api.time;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class TimeUtil {
	
	private static final ZoneId ZONE_MOSCOW = ZoneId.of("Europe/Moscow");
	private static final ZoneId ZONE_FOREX_FACTORY = ZoneId.of("America/New_York");

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm");
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DAY_FORMAT = DateTimeFormatter.ofPattern("dd MMMM");

    public static String formatDateTime(LocalDateTime dateTime) {
        return dateTime != null ? dateTime.format(DATE_FORMAT) : "Неизвестно";
    }

    public static String formatTime(LocalDateTime dateTime) {
        return dateTime != null ? dateTime.format(TIME_FORMAT) : "Неизвестно";
    }

    public static String formatDay(LocalDateTime dateTime) {
        return dateTime != null ? dateTime.format(DAY_FORMAT) : "Неизвестно";
    }

    public static boolean isToday(LocalDateTime dateTime) {
        return dateTime != null && dateTime.toLocalDate().equals(LocalDate.now());
    }

    public static boolean isTomorrow(LocalDateTime dateTime) {
        return dateTime != null && dateTime.toLocalDate().equals(nowMoscow().toLocalDate().plusDays(1));
    }

    public static LocalDateTime parseDateTime(String dateTimeStr) {
        try {
            return LocalDateTime.parse(dateTimeStr);
        } catch (Exception e) {
            try {
                return java.time.ZonedDateTime.parse(dateTimeStr).toLocalDateTime();
            } catch (Exception e2) {
                return null;
            }
        }
    }

    /**
     * Парсит дату и время в формате ForexFactory.
     * Поддерживает:
     *   - "12-07-2026 12:29am"  (всё в date, time пустой)
     *   - "12-07-2026" + "2:00pm"  (раздельно)
     *   - "Mon Dec 9" + "10:30am"  (тестовый формат)
     * @return LocalDateTime или null, если распознать не удалось
     */
    public static LocalDateTime parseForexFactoryDateTime(String date, String time) {
        if (date == null || date.isBlank()) return null;

        String combined = (date + " " + time).trim().replaceAll("\\s+", " ");

        // Разделяем дату и время по последнему пробелу,
        // если после него идёт что-то похожее на время (цифры + двоеточие)
        String datePart;
        String timePart = "";

        int lastSpace = combined.lastIndexOf(' ');
        if (lastSpace > 0 && containsTime(combined.substring(lastSpace))) {
            datePart = combined.substring(0, lastSpace).trim();
            timePart = combined.substring(lastSpace + 1).trim();
        } else {
            datePart = combined;
        }

        LocalDate localDate = parseDate(datePart);
        if (localDate == null) return null;

        LocalTime localTime = parseTime(timePart);
        if (localTime == null) localTime = LocalTime.MIDNIGHT;

        return LocalDateTime.of(localDate, localTime);
    }

    private static LocalDate parseDate(String dateStr) {
        if (dateStr == null || dateStr.isBlank()) return null;

        String[] patterns = {
                "MM-dd-yyyy",   // ← ForexFactory: 12-07-2026 = 7 ДЕКАБРЯ
                "yyyy-MM-dd",
                "EEE MMM d",
                "EEE MMM dd",
                "MMM d, yyyy",
                "MMM dd, yyyy"
        };

        for (String pattern : patterns) {
            try {
                return LocalDate.parse(dateStr,
                        DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH));
            } catch (Exception ignored) {}
        }
        return null;
    }

    /**
     * Ручной парсинг времени — без хрупких regex-замен.
     * Работает с "12:29am", "2:00pm", "10:30", "11:50pm", "12:01am".
     */
    private static LocalTime parseTime(String timeStr) {
        if (timeStr == null || timeStr.isBlank()) return null;

        String s = timeStr.trim().toLowerCase();
        boolean isPM = s.endsWith("pm");
        boolean isAM = s.endsWith("am");

        if (isAM || isPM) {
            s = s.substring(0, s.length() - 2).trim();
        }

        String[] parts = s.split(":");
        if (parts.length != 2) return null;

        try {
            int hour = Integer.parseInt(parts[0]);
            int minute = Integer.parseInt(parts[1]);

            if (isPM && hour < 12) hour += 12;
            if (isAM && hour == 12) hour = 0;

            return LocalTime.of(hour, minute);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static boolean containsTime(String str) {
        return str.matches("(?i).*\\d{1,2}:\\d{2}.*");
    }
    
    /**
     * Парсит строку экономического показателя в число.
     * Поддерживает форматы: "180K", "4.25%", "-0.7", "n/a".
     */
    public static Double parseEconomicValue(String val) {
        if (val == null || val.isBlank() || val.equalsIgnoreCase("n/a")) return null;
        
        String clean = val.replace("%", "")
                          .replace("K", "000")
                          .replace("M", "000000")
                          .replace(",", ".")
                          .trim();
        try {
            return Double.parseDouble(clean);
        } catch (NumberFormatException e) {
            return null;
        }
    }
    
    /**
      Конвертирует "голое" LocalDateTime из ForexFactory (EST/EDT) в московское время.
      ForexFactory XML не содержит таймзону — время всегда в America/New_York.
      America/New_York сам учитывает DST (EST зимой, EDT летом).
     */
    public static LocalDateTime toMoscowTime(LocalDateTime forexFactoryTime) {
        if (forexFactoryTime == null) return null;
        ZonedDateTime nyTime = forexFactoryTime.atZone(ZONE_FOREX_FACTORY);
        return nyTime.withZoneSameInstant(ZONE_MOSCOW).toLocalDateTime();
    }

    /**
      Текущее время в Москве. Использовать вместо LocalDateTime.now()
      для сравнения с новостями из ForexFactory.
     */
    public static LocalDateTime nowMoscow() {
        return LocalDateTime.now(ZONE_MOSCOW);
    }
}