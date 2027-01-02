package ru.dekabrictf.trading.core.trade.dao;

import com.j256.ormlite.dao.Dao;
import com.j256.ormlite.dao.DaoManager;
import com.j256.ormlite.support.ConnectionSource;
import ru.dekabrictf.trading.core.trade.entity.TradeLog;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

public class TradeLogDao {

    private static final ZoneId MSK = ZoneId.of("Europe/Moscow");
    private final Dao<TradeLog, Long> dao;

    public TradeLogDao(ConnectionSource connectionSource) throws SQLException {
        this.dao = DaoManager.createDao(connectionSource, TradeLog.class);
    }

    public void save(TradeLog trade) throws SQLException {
        dao.create(trade);
    }

    public List<TradeLog> getTodayTrades(long chatId) throws SQLException {
        LocalDateTime startOfDay = LocalDate.now(MSK).atStartOfDay();
        return dao.queryBuilder()
            .where()
            .eq("chat_id", chatId)
            .and()
            .ge("created_at", startOfDay)
            .query();
    }

    public int countTodayTrades(long chatId) throws SQLException {
        return getTodayTrades(chatId).size();
    }

    public double calculateTodayPnl(long chatId) throws SQLException {
        return getTodayTrades(chatId).stream()
            .mapToDouble(TradeLog::getPnl)
            .sum();
    }

    public boolean isFirstTradeLoss(long chatId) throws SQLException {
        List<TradeLog> todayTrades = getTodayTrades(chatId);
        if (todayTrades.isEmpty()) return false;
        return "LOSS".equals(todayTrades.get(0).getResult());
    }

    public TradeLog getLastTrade(long chatId) throws SQLException {
        return dao.queryForFirst(
            dao.queryBuilder()
                .orderBy("created_at", false)
                .limit(1L)
                .where()
                .eq("chat_id", chatId)
                .prepare()
        );
    }
}