package ru.dekabrictf.trading.api.aspect;

import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import ru.dekabrictf.trading.api.annotation.Aop;

@Slf4j
@NoArgsConstructor
public class RetryAspect implements MethodInterceptor {

    @Override
    public Object invoke(MethodInvocation invocation) throws Throwable {
        Aop.Retry retry = invocation.getMethod().getAnnotation(Aop.Retry.class);
        if (retry == null) {
            return invocation.proceed();
        }

        Throwable lastException = null;
        int maxAttempts = retry.maxAttempts();
        long delayMs = retry.delayMs();
        Class<? extends Throwable>[] retryOn = retry.on();

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                return invocation.proceed();
            } catch (Throwable e) {
                if (!shouldRetry(e, retryOn)) {
                    throw e;
                }
                lastException = e;
                if (attempt < maxAttempts) {
                    log.warn("⚠️ Retry #{}/{} для {}.{} после {}: {}",
                            attempt, maxAttempts,
                            invocation.getMethod().getDeclaringClass().getSimpleName(),
                            invocation.getMethod().getName(),
                            e.getClass().getSimpleName(),
                            e.getMessage());
                    Thread.sleep(delayMs);
                }
            }
        }
        throw lastException;
    }

    private boolean shouldRetry(Throwable e, Class<? extends Throwable>[] retryOn) {
        for (Class<? extends Throwable> type : retryOn) {
            if (type.isInstance(e)) return true;
        }
        return false;
    }
}