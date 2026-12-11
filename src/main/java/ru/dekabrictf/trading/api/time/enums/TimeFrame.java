package ru.dekabrictf.trading.api.time.enums;

public enum TimeFrame {

    M1(1, "1 минута"),
    M5(5, "5 минут"),
    M15(15, "15 минут"),
    M30(30, "30 минут"),
    H1(60, "1 час"),
    H4(240, "4 часа"),
    D1(1440, "1 день"),
    W1(10080, "1 неделя");

    private final int minutes;
    private final String displayName;

    TimeFrame(int minutes, String displayName) {
        this.minutes = minutes;
        this.displayName = displayName;
    }

    public int getMinutes() { return minutes; }
    public String getDisplayName() { return displayName; }

    public long getMillis() {
        return minutes * 60 * 1000L;
    }

    public static TimeFrame fromMinutes(int minutes) {
        for (TimeFrame tf : values()) {
            if (tf.minutes == minutes) return tf;
        }
        throw new IllegalArgumentException("Unknown timeframe: " + minutes + " minutes");
    }
}