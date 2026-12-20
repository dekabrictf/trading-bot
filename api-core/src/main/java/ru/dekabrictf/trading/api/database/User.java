package ru.dekabrictf.trading.api.database;

import com.j256.ormlite.field.DatabaseField;
import com.j256.ormlite.table.DatabaseTable;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@DatabaseTable(tableName = "users")
public class User {

    @DatabaseField(generatedId = true)
    private int id;

    @DatabaseField(columnName = "telegram_id", unique = true)
    private long telegramId;

    @DatabaseField(columnName = "username")
    private String username;

    @DatabaseField(columnName = "created_at")
    private String createdAt;

    public User(long telegramId, String username) {
        this.telegramId = telegramId;
        this.username = username;
        this.createdAt = java.time.LocalDateTime.now().toString();
    }
}