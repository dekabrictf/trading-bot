package ru.dekabrictf.trading.api.aspect;

import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import ru.dekabrictf.trading.api.annotation.Aop;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@NoArgsConstructor
public class CacheAspect implements MethodInterceptor {

    private final Map<String, CacheEntry> cache = new ConcurrentHashMap<>();

    public Object invoke(MethodInvocation invocation) throws Throwable {
        Aop.Cacheable cacheable = invocation.getMethod().getAnnotation(Aop.Cacheable.class);
        Aop.CacheEvict cacheEvict = invocation.getMethod().getAnnotation(Aop.CacheEvict.class);

        String className = invocation.getMethod().getDeclaringClass().getSimpleName();
        String methodName = invocation.getMethod().getName();

        if (cacheEvict != null) {
            if (cacheEvict.allEntries()) {
                cache.clear();
                log.debug("🗑 Кэш очищен полностью ({}.{})", className, methodName);
            } else {
                String key = resolveKey(cacheEvict.key(), invocation);
                cache.remove(key);
                log.debug("🗑 Кэш удалён по ключу '{}' ({}.{})", key, className, methodName);
            }
            return invocation.proceed();
        }

        if (cacheable != null) {
            String key = resolveKey(cacheable.key(), invocation);
            CacheEntry entry = cache.get(key);

            if (entry != null && !entry.isExpired()) {
                log.debug("✅ Кэш-попадение по '{}' ({}.{})", key, className, methodName);
                return entry.value();
            }

            Object result = invocation.proceed();
            cache.put(key, new CacheEntry(result, cacheable.ttlSeconds()));
            log.debug("💾 Кэш записан по '{}' с TTL {}с ({}.{})", key, cacheable.ttlSeconds(), className, methodName);
            return result;
        }

        return invocation.proceed();
    }

    private String resolveKey(String keyTemplate, MethodInvocation invocation) {
        if (keyTemplate != null && !keyTemplate.isBlank()) {
            return keyTemplate;
        }
        String className = invocation.getMethod().getDeclaringClass().getSimpleName();
        String methodName = invocation.getMethod().getName();
        StringBuilder sb = new StringBuilder(className).append(".").append(methodName).append("(");
        Object[] args = invocation.getArguments();
        for (int i = 0; i < args.length; i++) {
            if (i > 0) sb.append(",");
            sb.append(args[i] != null ? args[i].toString() : "null");
        }
        sb.append(")");
        return sb.toString();
    }

    private record CacheEntry(Object value, long ttlSeconds, long createdAt) {
        CacheEntry(Object value, long ttlSeconds) {
            this(value, ttlSeconds, System.currentTimeMillis());
        }

        boolean isExpired() {
            return ttlSeconds > 0 && (System.currentTimeMillis() - createdAt) > ttlSeconds * 1000;
        }
    }
}