package ru.namibios;

import lombok.extern.slf4j.Slf4j;

import java.nio.file.Files;
import java.nio.file.Paths;

@Slf4j
public class SynchronizationTask implements Runnable {

    private final String name;
    private final String filename;
    private final Processor processor;
    private final HttpService httpService;

    public SynchronizationTask(String name, String filename, Processor processor) {
        this.name = name;
        this.httpService = new HttpService();
        this.filename = filename;
        this.processor = processor;
    }

    @Override
    public void run() {
        try {
            log.info("start {} synchronization", name);
            byte[] bytes = Files.readAllBytes(Paths.get(filename));

            Integer status = processor.request(httpService, bytes);
            if (status == null || status != 200) {
                log.error("synchronization failed");
                return;
            }

            log.info("synchronization success");

        } catch (Exception e) {
            log.error("", e);
        }
        log.info("end {} synchronization", name);
    }
}