package ru.dekabrictf.trading.api.proxy;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.net.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
public class ProxyManager implements ProxyProvider {

    private final List<ProxyInfo> proxies;
    private final ConnectivityChecker checker;
    private final AtomicInteger currentIndex = new AtomicInteger(0);
    
    @Getter
    private volatile boolean proxyRequired = false;

    public ProxyManager(List<ProxyInfo> proxies, ConnectivityChecker checker) {
        this.proxies = new ArrayList<>(proxies);
        this.checker = checker;
    }

    @Override
    public Proxy getCurrentProxy() {
        if (!proxyRequired || proxies.isEmpty()) {
            return Proxy.NO_PROXY;
        }

        for (ProxyInfo proxy : proxies) {
            if (proxy.status() == ProxyStatus.ACTIVE) {
                return proxy.toProxy();
            }
        }

        int index = Math.abs(currentIndex.get() % proxies.size());
        return proxies.get(index).toProxy();
    }

    @Override
    public void reportFailure() {
        if (proxies.isEmpty()) return;

        int index = Math.abs(currentIndex.get() % proxies.size());
        ProxyInfo failed = proxies.get(index);
        proxies.set(index, failed.withStatus(ProxyStatus.DEAD));
        log.warn("Proxy marked as DEAD: {}:{}", failed.host(), failed.port());

        switchToNext();
    }

    @Override
    public void refresh() {
    	boolean accessible = checker.isDirectlyReachable();
        
        if (accessible && proxyRequired) {
            log.info("Telegram accessible from Russia, disabling proxy");
            proxyRequired = false;
            resetStatuses();
        } else if (!accessible && !proxyRequired) {
            log.info("Telegram blocked from Russia, enabling proxy");
            proxyRequired = true;
            resetStatuses();
        }
    }

    @Override
    public boolean isActive() {
        return !proxyRequired || proxies.stream()
            .anyMatch(p -> p.status() == ProxyStatus.ACTIVE);
    }

    private void switchToNext() {
        if (proxies.size() <= 1) {
            log.warn("No alternative proxies, falling back to direct connection");
            proxyRequired = false;
            return;
        }

        currentIndex.incrementAndGet();
        int nextIndex = Math.abs(currentIndex.get() % proxies.size());
        ProxyInfo next = proxies.get(nextIndex);
        log.info("Switched to proxy {}:{}", next.host(), next.port());
    }

    private void resetStatuses() {
        for (int i = 0; i < proxies.size(); i++) {
            proxies.set(i, proxies.get(i).withStatus(ProxyStatus.UNKNOWN));
        }
    }

    public List<ProxyInfo> getProxies() {
        return List.copyOf(proxies);
    }
}