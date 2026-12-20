package ru.dekabrictf.trading.api.scheduler;

import lombok.extern.slf4j.Slf4j;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
public class SafeTask implements Runnable {

    private static final int MAX_FAILURES_BEFORE_ALERT = 3;

    private final Runnable task;
    private final String taskName;
    private final AtomicInteger consecutiveFailures = new AtomicInteger();

    public SafeTask(Runnable task, String taskName) {
        this.task = Objects.requireNonNull(task, "task");
        this.taskName = Objects.requireNonNull(taskName, "taskName");
    }

    @Override
    public void run() {
        if (Thread.currentThread().isInterrupted()) {
            log.warn("Task '{}' skipped, thread interrupted", taskName);
            return;
        }
        try {
            task.run();
            consecutiveFailures.set(0);
        } catch (Exception e) {
            int failures = consecutiveFailures.incrementAndGet();
            log.error("Task '{}' failed (attempt {}): {}", taskName, failures, e.getMessage(), e);
            if (failures == MAX_FAILURES_BEFORE_ALERT) {
                log.error("CRITICAL: Task '{}' failed {} times consecutively", taskName, failures);
            }
        }
    }

    public String getTaskName() {
        return taskName;
    }

    public int getConsecutiveFailures() {
        return consecutiveFailures.get();
    }
}