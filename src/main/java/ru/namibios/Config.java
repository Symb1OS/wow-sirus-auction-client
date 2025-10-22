package ru.namibios;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Getter
public class Config {

    private static final Config INSTANCE = new Config();

    private final String host;
    private final Integer port;

    private final String path;

    private final Long schedulePriceDelay;
    private final Long scheduleHistoryDelay;

    private Config() {
        this.host = System.getProperty("host");
        this.port = Integer.parseInt(System.getProperty("port"));
        this.path = System.getProperty("auction.path");
        this.schedulePriceDelay = Long.parseLong(System.getProperty("schedule.price"));
        this.scheduleHistoryDelay = Long.parseLong(System.getProperty("schedule.history"));
    }

    public static Config getInstance() {
        return INSTANCE;
    }

    public void print() {
        log.info("host: {}", host);
        log.info("port: {}", port);
        log.info("auction file path: {}", path);
        log.info("schedulePriceDelay: {} seconds", schedulePriceDelay);
        log.info("scheduleHistoryDelay: {} seconds", scheduleHistoryDelay);
    }
}