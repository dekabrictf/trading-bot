package ru.dekabrictf.trading.api.time.periods;

import java.time.LocalDate;
import java.time.LocalDateTime;

import ru.dekabrictf.trading.api.time.DatePeriod;

public class Today extends DatePeriod {
    @Override
    public LocalDateTime getStart() {
        return LocalDate.now().atStartOfDay();
    }

    @Override
    public LocalDateTime getEnd() {
        return LocalDate.now().plusDays(1).atStartOfDay();
    }

    @Override
    public String getName() {
        return "Сегодня";
    }
}