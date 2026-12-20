package ru.dekabrictf.trading.bots.news.entity;

import com.j256.ormlite.field.DatabaseField;
import com.j256.ormlite.table.DatabaseTable;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@DatabaseTable(tableName = "user_settings")
public class UserSettings {
	
	public UserSettings(long chatId) {
	    this.chatId = chatId;
	}

    @DatabaseField(id = true, columnName = "chat_id")
    private long chatId;

    @DatabaseField(columnName = "session_start_time")
    private String sessionStartTime = "09:00";

    @DatabaseField(columnName = "session_end_time")
    private String sessionEndTime = "18:00";

    @DatabaseField(columnName = "trading_pairs", canBeNull = true)
    private String tradingPairs = "EUR/USD,GOLD";

    @DatabaseField(columnName = "notifications_enabled")
    private boolean notificationsEnabled = true;

    @DatabaseField(columnName = "user_enabled")
    private boolean userEnabled = true;
}