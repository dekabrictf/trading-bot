package database;

import java.sql.SQLException;

import com.j256.ormlite.jdbc.DataSourceConnectionSource;
import com.j256.ormlite.table.TableUtils;

import lombok.extern.slf4j.Slf4j;
import ru.dekabrictf.trading.api.database.BaseRepository;
import ru.dekabrictf.trading.api.database.DatabaseManager;
import ru.dekabrictf.trading.api.database.User;

@Slf4j
public class DatabaseTest {

    public static void main(String[] args) throws Exception {
        String jdbcUrl = "jdbc:mariadb://127.0.0.1:3306/trading_bot";
        String username = "mayorovv";
        String password = "mayorovv";

        log.info("Enable test Database API...");

        try {
            DatabaseManager dbManager = new DatabaseManager(jdbcUrl, username, password);
            log.info(" DatabaseManager create");

            var connectionSource = new DataSourceConnectionSource(dbManager.getDataSource(), jdbcUrl);

            TableUtils.createTableIfNotExists(connectionSource, User.class);
            log.info("Table 'users' created/checked");

            BaseRepository<User, Integer> userRepo = new BaseRepository<>(connectionSource, User.class);

            User testUser = new User(123456789L, "dekabrictf");
            userRepo.save(testUser);
            log.info("User saved: " + testUser);

   
            var found = userRepo.findById(testUser.getId());
            log.info("Search on ID: " + found.orElse(null));

            long count = userRepo.count();
            log.info("All users: " + count);

            connectionSource.close();
            dbManager.close();
            log.info("Database tested successfuly");

        } catch (SQLException e) {
            log.error("Error in test: " + e.getMessage());
            e.printStackTrace();
        }
    }
}