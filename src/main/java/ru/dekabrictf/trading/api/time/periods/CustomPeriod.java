package ru.dekabrictf.trading.api.time.periods;

import java.time.LocalDateTime;

import ru.dekabrictf.trading.api.time.DatePeriod;

public class CustomPeriod extends DatePeriod {
    private final LocalDateTime start;
    private final LocalDateTime end;
    private final String name;

    public CustomPeriod(LocalDateTime start, LocalDateTime end, String name) {
        this.start = start;
        this.end = end;
        this.name = name;
    }

    public LocalDateTime getStart() { return start; }

    public LocalDateTime getEnd() { return end; }
    
    public String getName() { return name; }
}