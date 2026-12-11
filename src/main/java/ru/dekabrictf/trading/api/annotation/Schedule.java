package ru.dekabrictf.trading.api.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Контейнер для аннотаций планировщика задач.
 * Обрабатывается не через AOP, а через ScheduledExecutorService.
 */
public @interface Schedule {

    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.METHOD)
    @interface Task {
        String name() default "";
        long initialDelayMs() default 0;
        long periodMs() default 60000; // 1 минута по умолчанию
    }
}