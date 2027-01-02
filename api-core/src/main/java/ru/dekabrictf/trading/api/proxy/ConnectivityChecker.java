package ru.dekabrictf.trading.api.proxy;

public interface ConnectivityChecker {
    /**
     * Проверяет доступность Telegram API из РФ.
     * @return true если доступен (прокси не нужен)
     */
	boolean isDirectlyReachable();
}