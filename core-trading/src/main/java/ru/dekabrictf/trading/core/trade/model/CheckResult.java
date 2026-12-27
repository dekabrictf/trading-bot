package ru.dekabrictf.trading.core.trade.model;

public record CheckResult(boolean allowed, String reason) {

    public static CheckResult ok() {
        return new CheckResult(true, "OK");
    }

    public static CheckResult blocked(String reason) {
        return new CheckResult(false, reason);
    }
}