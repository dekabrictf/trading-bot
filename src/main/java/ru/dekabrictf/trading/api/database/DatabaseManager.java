package ru.dekabrictf.trading.api.database;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import lombok.extern.slf4j.Slf4j;

import javax.sql.DataSource;

@Slf4j
public class DatabaseManager {

    private final HikariDataSource dataSource;

    public DatabaseManager(String jdbcUrl, String username, String password) {
        long start = System.currentTimeMillis();

        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(jdbcUrl);
        config.setUsername(username);
        config.setPassword(password);
        config.setDriverClassName("org.mariadb.jdbc.Driver");

        config.setMaximumPoolSize(10);
        config.setMinimumIdle(2);
        config.setConnectionTimeout(30000);
        config.setIdleTimeout(600000);
        config.setMaxLifetime(1800000);
        config.setPoolName("TradingBotPool");

        this.dataSource = new HikariDataSource(config);

        long duration = System.currentTimeMillis() - start;
        log.info("HikariCP pool initialized: " + config.getPoolName() + " [" + duration + " ms]");
    }

    public DataSource getDataSource() {
        return dataSource;
    }

    public void close() {
        if (dataSource != null && !dataSource.isClosed()) {
            long start = System.currentTimeMillis();
            dataSource.close();
            long duration = System.currentTimeMillis() - start;
            log.info("HikariCP pool closed [" + duration + " ms]");
        }
    }
}