package ru.dekabrictf.trading.api.config;

import lombok.Data;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class AppConfig {
    private AppInfo app;
    private Map<String, BotConfig> bots;
    private ProxyConfig proxy; 
    private List<ProxyConfig> proxies;
    private Long adminChatId;

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class AppInfo {
        private String name;
        private String version;
        private String environment;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class BotConfig {
        private boolean enabled = true;
        private String token;
        private boolean restrictAccess = true;  
        private long[] allowedUsers;
        private int updateIntervalMin = 5;
        private int alertMinutesBefore = 15;
        private String source;
        private List<String> pairs; 
        
        private String proxyHost;
        private int proxyPort;
        private String proxyType = "SOCKS5";
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ProxyConfig {
        private boolean enabled = false;
        private boolean fallbackOn429 = true; 
        private String host;
        private int port;
        private String type = "HTTP";
    }
}