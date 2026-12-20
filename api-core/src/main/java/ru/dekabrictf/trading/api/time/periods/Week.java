package ru.dekabrictf.trading.api.time.periods;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;

import ru.dekabrictf.trading.api.time.DatePeriod;

public class Week extends DatePeriod {
    @Override
    public LocalDateTime getStart() {
        return LocalDate.now().with(DayOfWeek.MONDAY).atStartOfDay();
    }

    @Override
    public LocalDateTime getEnd() {
        return LocalDate.now().with(DayOfWeek.SUNDAY).plusDays(1).atStartOfDay();
    }

    @Override
    public String getName() {
        return "Эта неделя";
    }
}