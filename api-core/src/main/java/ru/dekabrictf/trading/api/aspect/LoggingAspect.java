package ru.dekabrictf.trading.api.aspect;

import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import ru.dekabrictf.trading.api.annotation.Aop;

import java.util.Arrays;

@Slf4j
@NoArgsConstructor
public class LoggingAspect implements MethodInterceptor {

    @Override
    public Object invoke(MethodInvocation invocation) throws Throwable {
        Aop.Loggable loggable = invocation.getMethod().getAnnotation(Aop.Loggable.class);

        String className = invocation.getMethod().getDeclaringClass().getSimpleName();
        String methodName = invocation.getMethod().getName();
        boolean includeArgs = loggable != null && loggable.includeArgs();

        StringBuilder entryMsg = new StringBuilder("-> ").append(className).append(".").append(methodName);
        if (includeArgs) {
            entryMsg.append("(").append(formatArgs(invocation.getArguments())).append(")");
        } else {
            entryMsg.append("(...)");
        }
        log.debug(entryMsg.toString());

        long start = System.nanoTime();
        try {
            Object result = invocation.proceed();
            
            if (loggable != null && loggable.includeResult() && result != null) {
                log.debug("<- {}.{} = {} [{}ms]", className, methodName, formatArg(result), (System.nanoTime() - start) / 1_000_000);
            }
            return result;
        } catch (Throwable e) {
            log.error("X {}.{} выбросил {}: {}", className, methodName, e.getClass().getSimpleName(), e.getMessage());
            throw e;
        }
    }

    private String formatArgs(Object[] args) {
        if (args == null || args.length == 0) return "";
        return Arrays.stream(args)
                .map(this::formatArg)
                .reduce((a, b) -> a + ", " + b)
                .orElse("");
    }

    private String formatArg(Object arg) {
        if (arg == null) return "null";
        if (arg instanceof String s) return "\"" + s + "\"";
        if (arg.getClass().isArray()) return Arrays.toString((Object[]) arg);
        String str = arg.toString();
        return str.length() > 100 ? str.substring(0, 100) + "..." : str;
    }
}