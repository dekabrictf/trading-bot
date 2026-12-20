package ru.dekabrictf.trading.api.time;

import lombok.Getter;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
public class TimeRange {

    private final LocalDateTime start;
    private final LocalDateTime end;

    public TimeRange(LocalDateTime start, LocalDateTime end) {
        if (start.isAfter(end)) {
            throw new IllegalArgumentException("Start must be before end");
        }
        this.start = start;
        this.end = end;
    }

    public boolean contains(LocalDateTime time) {
        return !time.isBefore(start) && time.isBefore(end);
    }

    public Duration getDuration() {
        return Duration.between(start, end);
    }

    public long getHours() {
        return getDuration().toHours();
    }

    public static TimeRange today() {
        LocalDate today = LocalDate.now();
        return new TimeRange(today.atStartOfDay(), today.plusDays(1).atStartOfDay());
    }

    public static TimeRange tomorrow() {
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        return new TimeRange(tomorrow.atStartOfDay(), tomorrow.plusDays(1).atStartOfDay());
    }

    public static TimeRange week() {
        LocalDate now = LocalDate.now();
        LocalDate monday = now.with(DayOfWeek.MONDAY);
        LocalDate sundayEnd = now.with(DayOfWeek.SUNDAY).plusDays(1);
        return new TimeRange(monday.atStartOfDay(), sundayEnd.atStartOfDay());
    }

    public static TimeRange last24Hours() {
        LocalDateTime now = LocalDateTime.now();
        return new TimeRange(now.minusHours(24), now);
    }

    public static TimeRange custom(LocalDateTime start, LocalDateTime end) {
        return new TimeRange(start, end);
    }

    public TimeRange merge(TimeRange other) {
        LocalDateTime newStart = this.start.isBefore(other.start) ? this.start : other.start;
        LocalDateTime newEnd = this.end.isAfter(other.end) ? this.end : other.end;
        return new TimeRange(newStart, newEnd);
    }
}