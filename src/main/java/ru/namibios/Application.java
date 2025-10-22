package ru.namibios;

import lombok.extern.slf4j.Slf4j;

import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Slf4j
public class Application {

    public static void main(String[] args) {

        log.info("Start program..");

        Config.getInstance().print();

        FilterChain filterChain = new FilterChain(
                List.of(
                        new ConnectionValidator()
                )
        );

        if (filterChain.isBlock()) {
            return;
        }

        try (ScheduledExecutorService scheduledExecutorService = Executors.newScheduledThreadPool(2)) {
            scheduledExecutorService.scheduleAtFixedRate(
                    new SynchronizationTask("price", Config.getInstance().getPath(), HttpService::uploadPrice),
                    0,
                    Config.getInstance().getSchedulePriceDelay(),
                    TimeUnit.SECONDS);

            scheduledExecutorService.scheduleAtFixedRate(
                    new SynchronizationTask("posting history", Config.getInstance().getPath(), HttpService::uploadHistory),
                    0,
                    Config.getInstance().getScheduleHistoryDelay(),
                    TimeUnit.SECONDS);

            scheduledExecutorService.awaitTermination(Long.MAX_VALUE, TimeUnit.DAYS);

        } catch (Exception e) {
            log.error("", e);
        }

        log.info("End program..");
    }

}