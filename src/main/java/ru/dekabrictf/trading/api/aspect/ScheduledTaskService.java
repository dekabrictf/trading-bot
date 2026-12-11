package ru.dekabrictf.trading.api.aspect;

import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import ru.dekabrictf.trading.api.annotation.Schedule;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Slf4j
@NoArgsConstructor
public class ScheduledTaskService {

    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(4, r -> {
        Thread t = new Thread(r, "scheduled-task");
        t.setDaemon(true);
        return t;
    });

    public void register(Object bean, String methodName, Schedule.Task task) {
        String taskName = task.name().isBlank() ? methodName : task.name();

        scheduler.scheduleAtFixedRate(() -> {
            try {
                log.debug("⏰ Запуск задачи '{}'", taskName);
                bean.getClass().getMethod(methodName).invoke(bean);
            } catch (Exception e) {
                log.error("❌ Ошибка в задаче '{}': {}", taskName, e.getMessage(), e);
            }
        }, task.initialDelayMs(), task.periodMs(), TimeUnit.MILLISECONDS);

        log.info("📅 Задача '{}' зарегистрирована: задержка {}мс, период {}мс",
                taskName, task.initialDelayMs(), task.periodMs());
    }

    public void shutdown() {
        scheduler.shutdown();
        try {
            if (!scheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            scheduler.shutdownNow();
            Thread.currentThread().interrupt();
        }
        log.info("📅 Планировщик задач остановлен");
    }
}