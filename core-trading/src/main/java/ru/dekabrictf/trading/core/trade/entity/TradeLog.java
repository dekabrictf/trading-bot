package ru.dekabrictf.trading.core.trade.entity;

import com.j256.ormlite.field.DatabaseField;
import com.j256.ormlite.table.DatabaseTable;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@DatabaseTable(tableName = "trade_log")
public class TradeLog {

    @DatabaseField(generatedId = true)
    private long id;

    @DatabaseField(columnName = "chat_id")
    private long chatId;

    @DatabaseField(columnName = "pair")
    private String pair;

    @DatabaseField(columnName = "amount")
    private double amount;

    @DatabaseField(columnName = "direction")
    private String direction;

    @DatabaseField(columnName = "result")
    private String result;

    @DatabaseField(columnName = "pnl")
    private double pnl;

    @DatabaseField(columnName = "created_at")
    private LocalDateTime createdAt;

    public TradeLog(long chatId, String pair, double amount, String direction, String result, double pnl) {
        this.chatId = chatId;
        this.pair = pair;
        this.amount = amount;
        this.direction = direction;
        this.result = result;
        this.pnl = pnl;
        this.createdAt = LocalDateTime.now();
    }
}