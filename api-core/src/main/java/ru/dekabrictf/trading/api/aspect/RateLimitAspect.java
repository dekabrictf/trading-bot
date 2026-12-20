package ru.dekabrictf.trading.api.aspect;

import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import ru.dekabrictf.trading.api.annotation.Aop;
import ru.dekabrictf.trading.api.exception.RateLimitExceededException;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

@Slf4j
@NoArgsConstructor
public class RateLimitAspect implements MethodInterceptor {

    private final Map<String, Semaphore> semaphores = new ConcurrentHashMap<>();

    @Override
    public Object invoke(MethodInvocation invocation) throws Throwable {
        Aop.RateLimit rateLimit = invocation.getMethod().getAnnotation(Aop.RateLimit.class);
        if (rateLimit == null) {
            return invocation.proceed();
        }

        String key = invocation.getMethod().getDeclaringClass().getSimpleName()
                + "." + invocation.getMethod().getName();

        Semaphore semaphore = semaphores.computeIfAbsent(key,
                k -> new Semaphore(rateLimit.permitsPerSecond()));

        boolean acquired = semaphore.tryAcquire(rateLimit.timeoutMs(), TimeUnit.MILLISECONDS);
        if (!acquired) {
            log.warn("🚫 Rate limit превышен для {} ({} разрешений/с)", key, rateLimit.permitsPerSecond());
            throw new RateLimitExceededException("Rate limit exceeded for " + key);
        }

        try {
            return invocation.proceed();
        } finally {
            semaphore.release();
        }
    }
}