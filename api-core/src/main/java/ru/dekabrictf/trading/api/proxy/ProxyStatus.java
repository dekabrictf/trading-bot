package ru.dekabrictf.trading.api.proxy;

public enum ProxyStatus {
    UNKNOWN,      // ещё не проверяли
    ACTIVE,       // работает
    DEAD,         // упал
    CHECKING      // в процессе проверки
}