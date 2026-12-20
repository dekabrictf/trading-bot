package ru.dekabrictf.trading.api.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

public @interface Aop {

    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.METHOD)
    @interface Retry {
        int maxAttempts() default 3;
        long delayMs() default 1000;
        Class<? extends Throwable>[] on() default { Exception.class };
    }

    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.METHOD)
    @interface Cacheable {
        String key() default "";
        long ttlSeconds() default 3600;
    }

    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.METHOD)
    @interface CacheEvict {
        String key() default "";
        boolean allEntries() default false;
    }

    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.METHOD)
    @interface Loggable {
        boolean includeArgs() default true;
        boolean includeResult() default false;
    }

    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.METHOD)
    @interface RateLimit {
        int permitsPerSecond() default 10;
        int timeoutMs() default 5000;
    }
}