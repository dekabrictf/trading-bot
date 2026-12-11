package ru.dekabrictf.trading.api.time;

import java.time.LocalDateTime;

public abstract class DatePeriod {
    public abstract LocalDateTime getStart();
    public abstract LocalDateTime getEnd();
    public abstract String getName();

    public TimeRange getTimeRange() {
        return new TimeRange(getStart(), getEnd());
    }

    public boolean contains(LocalDateTime time) {
        return getTimeRange().contains(time);
    }

    public long getDurationHours() {
        return getTimeRange().getHours();
    }
}