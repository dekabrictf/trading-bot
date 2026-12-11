package ru.dekabrictf.trading.api.enums;

public enum Importance {
    LOW(1, "🟡", "Низкая"),
    MEDIUM(2, "🟠", "Средняя"),
    HIGH(3, "🔴", "Высокая");

    private final int level;
    private final String emoji;
    private final String displayName;

    Importance(int level, String emoji, String displayName) {
        this.level = level;
        this.emoji = emoji;
        this.displayName = displayName;
    }

    public int getLevel() { return level; }
    public String getEmoji() { return emoji; }
    public String getDisplayName() { return displayName; }

    public boolean isAtLeast(Importance other) {
        return this.level >= other.level;
    }

    public static Importance fromString(String value) {
        if (value == null) return LOW;
        try {
            return valueOf(value.toUpperCase());
        } catch (IllegalArgumentException e) {
            return LOW;
        }
    }
}