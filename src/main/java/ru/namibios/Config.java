package ru.namibios;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Getter
public class Config {

    private static final Config INSTANCE = new Config();

    private final String host;
    private final Integer port;
    private final String key;

    private final String path;

    private final Long schedulePriceDelay;
    private final Long scheduleHistoryDelay;

    private Config() {
        String host = System.getProperty("host");
        if (host == null || host.isEmpty() ) {
            log.error(MessageError.HOST);
            throw new RuntimeException();
        }

        String port = System.getProperty("port");
        if (port == null || port.isEmpty()) {
            log.error(MessageError.PORT);
            throw new RuntimeException();
        }

        String path = System.getProperty("auction.path");
        if (path == null || path.isEmpty()) {
            log.error(MessageError.PATH);
            throw new RuntimeException();
        }

        String key = System.getProperty("key");
        if (key == null || key.isEmpty()) {
            log.error(MessageError.KEY);
            throw new RuntimeException();
        }

        String schedulePriceDelay = System.getProperty("schedule.price");
        if (schedulePriceDelay == null || schedulePriceDelay.isEmpty()) {
            log.error(MessageError.SCHEDULE_PRICE_DELAY);
            throw new RuntimeException();
        }

        String scheduleHistoryDelay = System.getProperty("schedule.history");
        if (scheduleHistoryDelay == null || scheduleHistoryDelay.isEmpty()) {
            log.error(MessageError.SCHEDULE_HISTORY_DELAY);
            throw new RuntimeException();
        }

        this.host = host;
        this.port = Integer.parseInt(port);
        this.key = key;
        this.path = path;
        this.schedulePriceDelay = Long.parseLong(schedulePriceDelay);
        this.scheduleHistoryDelay = Long.parseLong(scheduleHistoryDelay);
    }

    public static Config getInstance() {
        return INSTANCE;
    }

    public void print() {
        log.info("host: {}", host);
        log.info("port: {}", port);
        log.info("key: {}", "installed");
        log.info("auction file path: {}", path);
        log.info("schedulePriceDelay: {} seconds", schedulePriceDelay);
        log.info("scheduleHistoryDelay: {} seconds", scheduleHistoryDelay);
    }
}