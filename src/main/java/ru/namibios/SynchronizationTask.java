package ru.namibios;

import lombok.extern.slf4j.Slf4j;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

@Slf4j
public class SynchronizationTask implements Runnable {

    private static final List<Integer> SUCCESS_STATUSES = List.of(200, 409);

    private final String name;
    private final String displayName;
    private final Processor processor;
    private final SyncStatusListener listener;
    private final HttpService httpService;

    public SynchronizationTask(String name, String displayName, Processor processor, SyncStatusListener listener) {
        this.name = name;
        this.displayName = displayName;
        this.processor = processor;
        this.listener = listener;
        this.httpService = new HttpService();
    }

    @Override
    public void run() {
        notifyListener(synchronize());
    }

    private SyncOutcome synchronize() {
        try {
            log.info("start {} synchronization", name);

            // Resolved on every run, so a changed setting takes effect without a restart.
            Path auctionFile = Config.getInstance().auctionFile();
            if (auctionFile == null || !Files.isRegularFile(auctionFile)) {
                log.error("Auction file not found: {}", auctionFile);
                return outcome(false, null, MessageError.AUCTION_FILE_NOT_FOUND);
            }

            byte[] bytes = Files.readAllBytes(auctionFile);

            Integer status = processor.request(httpService, bytes);
            if (status != null && SUCCESS_STATUSES.contains(status)) {
                log.info("synchronization success");
                return outcome(true, status, null);
            }

            log.error("synchronization failed, status: {}", status);
            return outcome(false, status,
                    status == null ? MessageError.NO_SERVER_RESPONSE : MessageError.SERVER_STATUS + status);

        } catch (Exception e) {
            log.error("", e);
            return outcome(false, null, MessageError.SYNC_FAILED);
        } finally {
            log.info("end {} synchronization", name);
        }
    }

    private SyncOutcome outcome(boolean success, Integer status, String message) {
        return new SyncOutcome(displayName, success, status, message, Instant.now());
    }

    private void notifyListener(SyncOutcome outcome) {
        if (listener == null) {
            return;
        }
        try {
            listener.onSync(outcome);
        } catch (Exception e) {
            // A failing view must never break the fixed-rate schedule.
            log.error("Sync status listener failed", e);
        }
    }
}
