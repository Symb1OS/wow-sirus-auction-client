package ru.namibios;

import lombok.extern.slf4j.Slf4j;

import java.net.Socket;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Slf4j
public class Application {

    public static void main(String[] args) {

        log.info("Start program..");

        String host = System.getProperty("host");
        log.info("host: {}", host);

        String port = System.getProperty("port");
        log.info("port: {}", port);

        if (!ping(host, port)) {
            log.error("{}:{} is not responding", host, port);
            return;
        }

        String auctionFilePath = System.getProperty("auction.path");
        log.info("auction file path: {}", auctionFilePath);

        long schedulePriceDelay = Long.parseLong(System.getProperty("schedule.price"));
        log.info("schedulePriceDelay: {} seconds", schedulePriceDelay);

        long scheduleHistoryDelay = Long.parseLong(System.getProperty("schedule.price"));
        log.info("scheduleHistoryDelay: {} seconds", schedulePriceDelay);

        try (ScheduledExecutorService scheduledExecutorService = Executors.newScheduledThreadPool(2)) {
            scheduledExecutorService.scheduleAtFixedRate(
                    new SynchronizationTask("price", auctionFilePath, HttpService::uploadPrice),
                    0,
                    schedulePriceDelay,
                    TimeUnit.SECONDS);

            scheduledExecutorService.scheduleAtFixedRate(
                    new SynchronizationTask("posting history", auctionFilePath, HttpService::uploadHistory),
                    0,
                    scheduleHistoryDelay,
                    TimeUnit.SECONDS);

            scheduledExecutorService.awaitTermination(Long.MAX_VALUE, TimeUnit.DAYS);

        } catch (Exception e) {
            log.error("", e);
        }

        log.info("End program..");
    }

    public static boolean ping(String host, String port) {
        try (Socket socket = new Socket(host, Integer.parseInt(port))) {
            return socket.isConnected();
        } catch (Exception e) {
            return false;
        }
    }
}