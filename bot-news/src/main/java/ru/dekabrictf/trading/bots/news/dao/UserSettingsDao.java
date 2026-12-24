package ru.dekabrictf.trading.bots.news.dao;

import com.j256.ormlite.dao.Dao;
import com.j256.ormlite.dao.DaoManager;
import com.j256.ormlite.jdbc.DataSourceConnectionSource;
import com.j256.ormlite.support.ConnectionSource;
import lombok.extern.slf4j.Slf4j;
import ru.dekabrictf.trading.bots.news.entity.UserSettings;

import javax.sql.DataSource;
import java.sql.SQLException;
import java.util.List;

@Slf4j
public class UserSettingsDao {

    private final Dao<UserSettings, Long> dao;

    public UserSettingsDao(DataSource dataSource) throws SQLException {
        ConnectionSource connectionSource = new DataSourceConnectionSource(dataSource, "jdbc:mariadb://dummy");
        this.dao = DaoManager.createDao(connectionSource, UserSettings.class);
        log.info("UserSettingsDao initialized");
    }

    public UserSettings findByChatId(long chatId) throws SQLException {
        return dao.queryForId(chatId);
    }

    public void saveOrUpdate(UserSettings settings) throws SQLException {
        dao.createOrUpdate(settings);
    }

    public List<UserSettings> findAll() throws SQLException {
        return dao.queryForAll();
    }
}