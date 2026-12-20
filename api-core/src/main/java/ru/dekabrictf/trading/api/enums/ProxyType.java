package ru.dekabrictf.trading.api.enums;

public enum ProxyType {
    HTTP("HTTP"),
    SOCKS5("SOCKS5");

    private final String displayName;

    ProxyType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static ProxyType fromString(String value) {
        if (value == null) return SOCKS5;
        try {
            return valueOf(value.toUpperCase());
        } catch (IllegalArgumentException e) {
            return SOCKS5;
        }
    }
}