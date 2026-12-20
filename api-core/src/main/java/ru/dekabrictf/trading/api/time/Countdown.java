package ru.dekabrictf.trading.api.time;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Map;

public class Countdown {
    private final LocalDateTime targetTime;
    private final LocalDateTime now;

    private Countdown(LocalDateTime targetTime, LocalDateTime now) {
        this.targetTime = targetTime;
        this.now = now;
    }

    public static Countdown from(LocalDateTime targetTime) {
        return new Countdown(targetTime, TimeUtil.nowMoscow());
    }

    public boolean isExpired() {
        return targetTime.isBefore(now);
    }

    public long getMinutesLeft() {
        return ChronoUnit.MINUTES.between(now, targetTime);
    }

    public long getHoursLeft() {
        return ChronoUnit.HOURS.between(now, targetTime);
    }

    /**
     * Форматирует с использованием шаблонов из lang.json.
     */
    public String format(Map<String, String> templates) {
        if (isExpired()) return templates.getOrDefault("countdown_expired", "Уже прошло");

        long totalMinutes = getMinutesLeft();
        long hours = totalMinutes / 60;
        long minutes = totalMinutes % 60;

        if (hours >= 24) {
            long days = hours / 24;
            return templates.getOrDefault("countdown_days", "Через {days} дн. {hours} ч.")
                    .replace("{days}", String.valueOf(days))
                    .replace("{hours}", String.valueOf(hours % 24));
        } else if (hours > 0) {
            return templates.getOrDefault("countdown_hours", "Через {hours} ч. {minutes} мин.")
                    .replace("{hours}", String.valueOf(hours))
                    .replace("{minutes}", String.valueOf(minutes));
        } else {
            return templates.getOrDefault("countdown_minutes", "Через {minutes} мин.")
                    .replace("{minutes}", String.valueOf(minutes));
        }
    }

    public String formatShort() {
        if (isExpired()) return "Прошло";
        long minutes = getMinutesLeft();
        if (minutes >= 60) {
            return (minutes / 60) + "ч";
        }
        return minutes + "м";
    }
}