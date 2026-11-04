package ru.namibios;

import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Owns the scheduled synchronization streams.
 *
 * The schedule is armed by the first manual synchronization and is never started by the application
 * itself, so the client sends nothing until the user asks for it. Restarting a running scheduler is
 * how a changed interval is applied.
 */
@Slf4j
public class SchedulerManager {

    private static final String PRICE_STREAM = "price";
    private static final String PRICE_LABEL = "Цены";
    private static final String HISTORY_STREAM = "posting history";
    private static final String HISTORY_LABEL = "Лоты";

    private static final int POOL_SIZE = 2;

    private final SyncStatusListener listener;

    private ScheduledExecutorService executor;

    public SchedulerManager(SyncStatusListener listener) {
        this.listener = listener;
    }

    public synchronized void start(Config config) {
        stop();

        long priceDelay = delay(config.getSchedulePriceDelay());
        long historyDelay = delay(config.getScheduleHistoryDelay());

        executor = Executors.newScheduledThreadPool(POOL_SIZE);
        // The initial delay equals the interval: arming or restarting the schedule never sends
        // anything on its own, so the only immediate synchronization is the one the user asked for.
        executor.scheduleAtFixedRate(priceTask(), priceDelay, priceDelay, TimeUnit.SECONDS);
        executor.scheduleAtFixedRate(historyTask(), historyDelay, historyDelay, TimeUnit.SECONDS);

        log.info("Scheduler started: price {}s, history {}s", priceDelay, historyDelay);
    }

    /** The schedule runs only from the first manual synchronization onwards. */
    public synchronized boolean isRunning() {
        return executor != null;
    }

    /**
     * Runs both streams once, outside of the schedule. There is no queueing: a request that arrives
     * while the streams are already running is simply submitted alongside them, which is why the
     * window allows exactly one manual synchronization per session.
     */
    public synchronized void syncNow() {
        if (executor == null) {
            log.warn("No schedule is running, the manual synchronization was dropped");
            return;
        }

        submit(executor);
    }

    public synchronized void stop() {
        if (executor == null) {
            return;
        }
        executor.shutdownNow();
        executor = null;
        log.info("Scheduler stopped");
    }

    private void submit(ScheduledExecutorService target) {
        target.execute(priceTask());
        target.execute(historyTask());
    }

    private SynchronizationTask priceTask() {
        return new SynchronizationTask(PRICE_STREAM, PRICE_LABEL, HttpService::uploadPrice, listener);
    }

    private SynchronizationTask historyTask() {
        return new SynchronizationTask(HISTORY_STREAM, HISTORY_LABEL, HttpService::uploadHistory, listener);
    }

    private static long delay(Long value) {
        return value == null ? Config.DEFAULT_SCHEDULE_DELAY : value;
    }
}
