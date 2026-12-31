package ru.dekabrictf.trading.api.scheduler;

import lombok.extern.slf4j.Slf4j;
import ru.dekabrictf.trading.api.telegram.MessageSender;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
public class SafeTask implements Runnable {

    private static final int MAX_FAILURES_BEFORE_ALERT = 3;

    private final Runnable task;
    private final String taskName;
    private final MessageSender sender;
    private final Long adminChatId;
    private final AtomicInteger consecutiveFailures = new AtomicInteger();

    public SafeTask(Runnable task, String taskName, MessageSender sender, Long adminChatId) {
        this.task = Objects.requireNonNull(task, "task");
        this.taskName = Objects.requireNonNull(taskName, "taskName");
        this.sender = sender;
        this.adminChatId = adminChatId;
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
        } catch (Throwable t) {
            int failures = consecutiveFailures.incrementAndGet();
            log.error("Task '{}' failed (attempt {}): {}", taskName, failures, t.getMessage(), t);
            if (failures == MAX_FAILURES_BEFORE_ALERT && sender != null && adminChatId != null) {
                String alert = String.format("🚨 CRITICAL: Task '%s' failed %d times consecutively\n%s",
                    taskName, failures, t.getMessage());
                sender.sendHtml(adminChatId, alert);
            }
        }
    }

    public String getTaskName() { return taskName; }
    public int getConsecutiveFailures() { return consecutiveFailures.get(); }
}