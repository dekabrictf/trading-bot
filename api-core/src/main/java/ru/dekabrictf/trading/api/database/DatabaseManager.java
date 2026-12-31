package ru.dekabrictf.trading.api.database;

import com.j256.ormlite.jdbc.DataSourceConnectionSource;
import com.j256.ormlite.jdbc.db.MysqlDatabaseType;
import com.j256.ormlite.support.ConnectionSource;
import com.j256.ormlite.table.TableUtils;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import lombok.extern.slf4j.Slf4j;

import javax.sql.DataSource;
import java.sql.SQLException;

@Slf4j
public class DatabaseManager {

    private final HikariDataSource dataSource;

    public DatabaseManager(HikariConfig config) {
        long start = System.currentTimeMillis();
        this.dataSource = new HikariDataSource(config);
        long duration = System.currentTimeMillis() - start;
        log.info("HikariCP pool initialized: {} [{} ms]", config.getPoolName(), duration);
    }

    public DataSource getDataSource() {
        return dataSource;
    }

    public void createTablesIfNotExist(Class<?> entityClass) throws Exception {
        try (ConnectionSource cs = new DataSourceConnectionSource(dataSource, new MysqlDatabaseType())) {
            TableUtils.createTableIfNotExists(cs, entityClass);
            log.info("Table created/verified: {}", entityClass.getSimpleName());
        } catch (SQLException e) {
            log.error("Failed to create table for {}", entityClass.getSimpleName(), e);
            throw new RuntimeException("DB table init failed", e);
        }
    }

    public void close() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
            log.info("HikariCP pool closed");
        }
    }
}