package ru.dekabrictf.trading.api.database;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import lombok.extern.slf4j.Slf4j;
import ru.dekabrictf.trading.bots.news.dao.UserSettingsDao;

import java.sql.SQLException;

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
        config.setPoolName("TradingCorePool");

        this.dataSource = new HikariDataSource(config);

        long duration = System.currentTimeMillis() - start;
        log.info("HikariCP pool initialized: " + config.getPoolName() + " [" + duration + " ms]");
    }

    public DataSource getDataSource() {
        return dataSource;
    }
    
    public void createTablesIfNotExist(Class<?> clazz) {
        try {
            com.j256.ormlite.jdbc.DataSourceConnectionSource connectionSource = 
                new com.j256.ormlite.jdbc.DataSourceConnectionSource(dataSource, "jdbc:mariadb://dummy");
            com.j256.ormlite.table.TableUtils.createTableIfNotExists(connectionSource, clazz);
            log.info("Table created/verified: {}", clazz.getSimpleName());
        } catch (Exception e) {
            log.error("Error creating table: {}", e.getMessage(), e);
        }
    }
    
    public UserSettingsDao getUserSettingsDao() {
        try {
            return new UserSettingsDao(dataSource);
        } catch (SQLException e) {
            log.error("Error creating UserSettingsDao: {}", e.getMessage(), e);
            throw new RuntimeException(e);
        }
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