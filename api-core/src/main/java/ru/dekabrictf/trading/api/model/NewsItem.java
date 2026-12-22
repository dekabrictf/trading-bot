package ru.dekabrictf.trading.api.model;

import com.j256.ormlite.field.DatabaseField;
import com.j256.ormlite.table.DatabaseTable;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import ru.dekabrictf.trading.api.database.LocalDateTimePersister;
import ru.dekabrictf.trading.api.enums.Importance;
import ru.dekabrictf.trading.api.time.TimeUtil;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@DatabaseTable(tableName = "news_items")
public class NewsItem {

    @DatabaseField(generatedId = true)
    private int id;

    @DatabaseField(columnName = "event_time", persisterClass = LocalDateTimePersister.class)
    private LocalDateTime eventTime;

    @DatabaseField(columnName = "currency")
    private String currency;

    @DatabaseField(columnName = "importance")
    private String importance; 

    @DatabaseField(columnName = "title")
    private String title;

    @DatabaseField(columnName = "forecast")
    private String forecast;

    @DatabaseField(columnName = "actual")
    private String actual;

    @DatabaseField(columnName = "previous")
    private String previous;

    @DatabaseField(columnName = "source")
    private String source; 

    @DatabaseField(columnName = "created_at", persisterClass = LocalDateTimePersister.class)
    private LocalDateTime createdAt;

    public NewsItem(LocalDateTime eventTime, String currency, Importance importance,
                    String title, String forecast, String actual, String previous, String source) {
        this.eventTime = eventTime;
        this.currency = currency;
        this.importance = importance.name();
        this.title = title;
        this.forecast = forecast;
        this.actual = actual;
        this.previous = previous;
        this.source = source;
        this.createdAt = TimeUtil.nowMoscow();
    }

    public Importance getImportanceEnum() {
        return Importance.fromString(importance);
    }
}