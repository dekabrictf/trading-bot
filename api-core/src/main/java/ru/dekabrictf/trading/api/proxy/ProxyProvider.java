package ru.dekabrictf.trading.api.proxy;

import java.net.Proxy;

public interface ProxyProvider {
    
    /**
     * Возвращает текущий прокси для использования.
     */
    Proxy getCurrentProxy();
    
    /**
     * Сообщает провайдеру о неудачном соединении (для ротации).
     */
    void reportFailure();
    
    /**
     * Принудительная перепроверка доступности.
     */
    void refresh();
    
    /**
     * Возвращает true если прокси активен.
     */
    boolean isActive();
}