package ru.dekabrictf.trading.api.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Контейнер для аннотаций Config API.
 * Позволяет декларативно описывать маппинг, валидацию и источники конфигов.
 */
public @interface Config {

    /**
     * Источник конфигурации. Вешается на класс.
     */
    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.TYPE)
    @interface Source {
        Type type() default Type.JSON;
        String path() default "";

        enum Type { JSON, ENV, DB }
    }

    /**
     * Префикс для всех ключей в классе. Вешается на класс.
     * Например, @Prefix("database") + @Key("url") = "database.url"
     */
    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.TYPE)
    @interface Prefix {
        String value();
    }

    /**
     * Маппинг поля на ключ в конфиге. Вешается на поле.
     */
    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.FIELD)
    @interface Key {
        String value();
    }

    /**
     * Значение по умолчанию, если ключ отсутствует. Вешается на поле.
     */
    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.FIELD)
    @interface Default {
        String value();
    }

    /**
     * Валидация поля. Вешается на поле.
     */
    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.FIELD)
    @interface Validation {
        boolean required() default false;
        double min() default Double.MIN_VALUE;
        double max() default Double.MAX_VALUE;
        String pattern() default "";
    }

    /**
     * Пометка чувствительного поля (пароль, токен).
     * Не логировать, маскировать при сериализации.
     */
    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.FIELD)
    @interface Secret {
    }
}