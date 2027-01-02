package ru.dekabrictf.trading.api.proxy;

import org.junit.jupiter.api.Test;
import java.net.Proxy;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProxyManagerTest {

    @Test
    void shouldReturnNoProxyWhenNotRequired() {
        ConnectivityChecker checker = mock(ConnectivityChecker.class);
        when(checker.isDirectlyReachable());
        
        ProxyManager manager = new ProxyManager(List.of(), checker);
        manager.refresh();
        
        assertEquals(Proxy.NO_PROXY, manager.getCurrentProxy());
        assertFalse(manager.isProxyRequired());
    }

    @Test
    void shouldEnableProxyWhenBlocked() {
        ConnectivityChecker checker = mock(ConnectivityChecker.class);
        when(checker.isDirectlyReachable());
        
        List<ProxyInfo> proxies = List.of(
            new ProxyInfo("proxy1.example.com", 1080, Proxy.Type.SOCKS, ProxyStatus.UNKNOWN)
        );
        
        ProxyManager manager = new ProxyManager(proxies, checker);
        manager.refresh();
        
        assertTrue(manager.isProxyRequired());
        assertNotEquals(Proxy.NO_PROXY, manager.getCurrentProxy());
    }

    @Test
    void shouldMarkProxyDeadOnFailure() {
        ConnectivityChecker checker = mock(ConnectivityChecker.class);
        when(checker.isDirectlyReachable());
        
        List<ProxyInfo> proxies = List.of(
            new ProxyInfo("proxy1.example.com", 1080, Proxy.Type.SOCKS, ProxyStatus.ACTIVE),
            new ProxyInfo("proxy2.example.com", 1080, Proxy.Type.SOCKS, ProxyStatus.ACTIVE)
        );
        
        ProxyManager manager = new ProxyManager(proxies, checker);
        manager.refresh();
        manager.reportFailure();
        
        assertEquals(ProxyStatus.DEAD, manager.getProxies().get(0).status());
    }

    @Test
    void shouldDisableProxyWhenAccessibleAgain() {
        ConnectivityChecker checker = mock(ConnectivityChecker.class);
        when(checker.isDirectlyReachable())
            .thenReturn(false)
            .thenReturn(true);
        
        ProxyManager manager = new ProxyManager(List.of(), checker);
        manager.refresh();
        assertTrue(manager.isProxyRequired());
        
        manager.refresh();
        assertFalse(manager.isProxyRequired());
    }
}