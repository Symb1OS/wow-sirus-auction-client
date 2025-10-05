package ru.namibios;

import lombok.extern.slf4j.Slf4j;

import java.nio.file.Files;
import java.nio.file.Paths;

@Slf4j
public class SynchronizationHistoryTask implements Runnable {

    private final String filename;
    private final HttpService httpService;

    public SynchronizationHistoryTask(String filename) {
        this.filename = filename;
        this.httpService = new HttpService();
    }

    @Override
    public void run() {
        log.info("start synchronization history task");
        try {

            byte[] bytes = Files.readAllBytes(Paths.get(filename));

            Integer status = httpService.uploadHistory(bytes);
            if (status == 200) {
                log.info("synchronization success");
            }

        } catch (Exception e) {
            log.error("", e);
        }
        log.info("end synchronization history task");
    }
}