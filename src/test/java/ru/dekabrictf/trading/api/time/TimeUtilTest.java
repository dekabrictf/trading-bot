package ru.dekabrictf.trading.api.time;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

public class TimeUtilTest {

    @Test
    public void testForexFactoryFormat() {
        // Реальный формат из XML: всё в одном поле date
        LocalDateTime result = TimeUtil.parseForexFactoryDateTime("12-07-2026 12:29am", "");

        assertNotNull(result, "Дата должна распарситься");
        assertEquals(2026, result.getYear());
        assertEquals(7, result.getMonthValue());
        assertEquals(12, result.getDayOfMonth());
        assertEquals(0, result.getHour(), "12:29am = 0 часов");
        assertEquals(29, result.getMinute());
        System.out.println("✅ ForexFactory формат: " + result);
    }

    @Test
    public void testSeparateDateAndTime() {
        // Раздельные поля: date + time
        LocalDateTime result = TimeUtil.parseForexFactoryDateTime("12-07-2026", "2:00pm");

        assertNotNull(result, "Дата должна распарситься");
        assertEquals(14, result.getHour(), "2:00pm = 14 часов");
        assertEquals(0, result.getMinute());
        System.out.println("✅ Раздельный формат: " + result);
    }

    @Test
    public void testTestFormat() {
        // Тестовый формат из мока: "Mon Dec 9" + "10:30am"
        LocalDateTime result = TimeUtil.parseForexFactoryDateTime("Mon Dec 9", "10:30am");

        assertNotNull(result, "Дата должна распарситься");
        assertEquals(10, result.getHour());
        assertEquals(30, result.getMinute());
        System.out.println("✅ Тестовый формат: " + result);
    }

    @Test
    public void testPm12() {
        // Полдень: 12:00pm = 12 часов
        LocalDateTime result = TimeUtil.parseForexFactoryDateTime("12-07-2026 12:00pm", "");
        assertNotNull(result);
        assertEquals(12, result.getHour());
        System.out.println("✅ Полдень: " + result);
    }

    @Test
    public void testMidnightAm() {
        // Полночь: 12:01am = 0 часов
        LocalDateTime result = TimeUtil.parseForexFactoryDateTime("12-07-2026 12:01am", "");
        assertNotNull(result);
        assertEquals(0, result.getHour());
        assertEquals(1, result.getMinute());
        System.out.println("✅ Полночь: " + result);
    }

    @Test
    public void testInvalidDate() {
        LocalDateTime result = TimeUtil.parseForexFactoryDateTime("invalid", "");
        assertNull(result, "Некорректная дата должна вернуть null");
        System.out.println("✅ Некорректная дата вернула null");
    }
}