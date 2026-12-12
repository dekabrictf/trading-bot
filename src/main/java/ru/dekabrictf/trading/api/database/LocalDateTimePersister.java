package ru.dekabrictf.trading.api.database;

import com.j256.ormlite.field.FieldType;
import com.j256.ormlite.field.SqlType;
import com.j256.ormlite.field.types.StringType;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class LocalDateTimePersister extends StringType {

    private static final LocalDateTimePersister instance = new LocalDateTimePersister();
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private LocalDateTimePersister() {
        super(SqlType.STRING, new Class<?>[]{LocalDateTime.class});
    }

    public static LocalDateTimePersister getSingleton() {
        return instance;
    }

    @Override
    public Object javaToSqlArg(FieldType fieldType, Object javaObject) throws SQLException {
        if (javaObject == null) return null;
        return ((LocalDateTime) javaObject).format(FORMATTER);
    }

    @Override
    public Object sqlArgToJava(FieldType fieldType, Object sqlArg, int columnPos) throws SQLException {
        if (sqlArg == null) return null;
        return LocalDateTime.parse((String) sqlArg, FORMATTER);
    }
}