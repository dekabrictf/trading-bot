package ru.dekabrictf.trading.api.config;

import lombok.Data;

@Data
public class DatabaseConfig {
    private String jdbcUrl;
    private String username;
    private String password;
    private int maximumPoolSize = 10;
    private int connectionTimeoutMs = 30000;
}