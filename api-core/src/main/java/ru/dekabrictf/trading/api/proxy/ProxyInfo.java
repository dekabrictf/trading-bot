package ru.dekabrictf.trading.api.proxy;

import java.net.InetSocketAddress;
import java.net.Proxy;

public record ProxyInfo(
    String host,
    int port,
    Proxy.Type type,
    ProxyStatus status
) {
    public Proxy toProxy() {
        return new Proxy(type, new InetSocketAddress(host, port));
    }
    
    public ProxyInfo withStatus(ProxyStatus newStatus) {
        return new ProxyInfo(host, port, type, newStatus);
    }
}