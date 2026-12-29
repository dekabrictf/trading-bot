package ru.dekabrictf.trading.api.database;

import com.j256.ormlite.dao.Dao;
import com.j256.ormlite.dao.DaoManager;
import com.j256.ormlite.support.ConnectionSource;
import lombok.extern.slf4j.Slf4j;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

@Slf4j
public class BaseRepository<T, ID> {

    private final Dao<T, ID> dao;
    private final String entityName;

    public BaseRepository(ConnectionSource connectionSource, Class<T> entityClass) {
        long start = System.currentTimeMillis();
        try {
            this.dao = DaoManager.createDao(connectionSource, entityClass);
            this.entityName = entityClass.getSimpleName();
            long duration = System.currentTimeMillis() - start;
            log.info("DAO created for {} [{} ms]", entityName, duration);
        } catch (SQLException e) {
            throw new RuntimeException("Failed to create DAO for " + entityClass.getSimpleName(), e);
        }
    }

    public T save(T entity) {
        long start = System.currentTimeMillis();
        try {
            dao.createOrUpdate(entity);
            long duration = System.currentTimeMillis() - start;
            log.debug("Saved {} [{} ms]", entityName, duration);
            return entity;
        } catch (SQLException e) {
            log.error("Failed to save {}: {}", entityName, e.getMessage());
            throw new RuntimeException("Failed to save entity", e);
        }
    }

    public Optional<T> findById(ID id) {
        long start = System.currentTimeMillis();
        try {
            T result = dao.queryForId(id);
            long duration = System.currentTimeMillis() - start;
            if (result != null) {
                log.debug("Found {} by id={} [{} ms]", entityName, id, duration);
            } else {
                log.debug("{} not found by id={} [{} ms]", entityName, id, duration);
            }
            return Optional.ofNullable(result);
        } catch (SQLException e) {
            log.error("Failed to find {} by id: {}", entityName, e.getMessage());
            throw new RuntimeException("DB read failed", e);
        }
    }

    public List<T> findAll() {
        long start = System.currentTimeMillis();
        try {
            List<T> result = dao.queryForAll();
            long duration = System.currentTimeMillis() - start;
            log.debug("Found {} {} records [{} ms]", result.size(), entityName, duration);
            return result;
        } catch (SQLException e) {
            log.error("Failed to load all {}: {}", entityName, e.getMessage());
            throw new RuntimeException("Database read failed for " + entityName, e); 
        }
    }

    public boolean deleteById(ID id) {
        long start = System.currentTimeMillis();
        try {
            int deleted = dao.deleteById(id);
            long duration = System.currentTimeMillis() - start;
            log.debug("Deleted {} by id={} [{} ms]", entityName, id, duration);
            return deleted > 0;
        } catch (SQLException e) {
            log.error("Failed to delete {} by id: {}", entityName, e.getMessage());
            throw new RuntimeException("DB delete failed", e);
        }
    }

    public long count() {
        long start = System.currentTimeMillis();
        try {
            long count = dao.countOf();
            long duration = System.currentTimeMillis() - start;
            log.debug("{} count: {} [{} ms]", entityName, count, duration);
            return count;
        } catch (SQLException e) {
            log.error("Failed to count {}: {}", entityName, e.getMessage());
            throw new RuntimeException("Database count failed for " + entityName, e);
        }
    }
}