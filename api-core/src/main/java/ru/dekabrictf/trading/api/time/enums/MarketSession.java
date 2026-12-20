package ru.dekabrictf.trading.api.time.enums;

import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

public enum MarketSession {

    ASIAN("Азиатская", LocalTime.of(0, 0), LocalTime.of(9, 0), ZoneId.of("Asia/Tokyo")),
    EUROPEAN("Европейская", LocalTime.of(9, 0), LocalTime.of(17, 0), ZoneId.of("Europe/London")),
    AMERICAN("Американская", LocalTime.of(13, 0), LocalTime.of(22, 0), ZoneId.of("America/New_York"));

    private final String displayName;
    private final LocalTime start;
    private final LocalTime end;
    private final ZoneId timezone;

    MarketSession(String displayName, LocalTime start, LocalTime end, ZoneId timezone) {
        this.displayName = displayName;
        this.start = start;
        this.end = end;
        this.timezone = timezone;
    }

    public String getDisplayName() { return displayName; }
    public LocalTime getStart() { return start; }
    public LocalTime getEnd() { return end; }
    public ZoneId getTimezone() { return timezone; }

    public boolean isActiveNow() {
        ZonedDateTime now = ZonedDateTime.now(timezone);
        LocalTime currentTime = now.toLocalTime();
        return !currentTime.isBefore(start) && currentTime.isBefore(end);
    }

    public boolean isActiveAt(LocalTime time) {
        return !time.isBefore(start) && time.isBefore(end);
    }

    public static MarketSession getCurrentSession() {
        for (MarketSession session : values()) {
            if (session.isActiveNow()) return session;
        }
        return ASIAN;
    }
}