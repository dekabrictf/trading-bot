package ru.dekabrictf.trading.api.proxy;

import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.net.*;
import java.util.List;

@Slf4j
public class CustomProxySelector extends ProxySelector {

    private final ProxyProvider provider;
    private final ProxySelector defaultSelector;

    public CustomProxySelector(ProxyProvider provider) {
        this.provider = provider;
        this.defaultSelector = ProxySelector.getDefault();
    }

    @Override
    public List<Proxy> select(URI uri) {
        if (isTelegramHost(uri)) {
            Proxy proxy = provider.getCurrentProxy();
            if (proxy != Proxy.NO_PROXY) {
                log.debug("Using proxy for {}", uri.getHost());
                return List.of(proxy);
            }
        }
        return defaultSelector.select(uri);
    }

    @Override
    public void connectFailed(URI uri, SocketAddress sa, IOException ioe) {
        if (isTelegramHost(uri)) {
            log.warn("Connection failed to Telegram via {}, reporting failure", sa);
            provider.reportFailure();
        }
        defaultSelector.connectFailed(uri, sa, ioe);
    }

    private boolean isTelegramHost(URI uri) {
        return uri.getHost() != null && uri.getHost().contains("telegram.org");
    }
}