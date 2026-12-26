package ru.namibios;

import lombok.extern.slf4j.Slf4j;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

@Slf4j
public class SynchronizationTask implements Runnable {

    private static final List<Integer> SUCCESS_STATUSES = List.of(200, 409);

    private static final int UNAUTHORIZED = 401;
    private static final int FORBIDDEN = 403;
    private static final int TOO_MANY_REQUESTS = 429;

    /** The backend already has this exact upload; the GUI log explains how to get fresh data. */
    private static final int DUPLICATE = 409;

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

            HttpService.UploadResult upload = processor.request(httpService, bytes);
            Integer status = upload == null ? null : upload.status();
            if (status != null && SUCCESS_STATUSES.contains(status)) {
                if (status == DUPLICATE) {
                    log.info("duplicate file, already synchronized; rescan in Auctionator and /reload to refresh");
                } else {
                    log.info("synchronization success");
                }
                SyncResponse response = upload.response();
                if (response != null && !response.success()) {
                    log.error("synchronization rejected by server: {}", response.message());
                    return outcome(false, status, failureReason(response.message()));
                }
                return outcome(true, status, null,
                        response == null ? null : response.updatedCount(),
                        response == null ? null : response.scanTimestamp());
            }

            log.error("synchronization failed, status: {}", status);
            return outcome(false, status, failureMessage(status));

        } catch (Exception e) {
            log.error("", e);
            return outcome(false, null, MessageError.SYNC_FAILED);
        } finally {
            log.info("end {} synchronization", name);
        }
    }

    /**
     * Turns the server status into a message the user can act on. The backend answers 401 for an
     * unknown key, 403 for a tariff without synchronization and 429 for too frequent uploads; any
     * other status stays a plain code, because there is nothing the user could do about it.
     */
    private static String failureReason(String message) {
        return message == null || message.isBlank() ? MessageError.SYNC_FAILED : message;
    }

    private static String failureMessage(Integer status) {
        if (status == null) {
            return MessageError.NO_SERVER_RESPONSE;
        }
        return switch (status) {
            case UNAUTHORIZED -> MessageError.INVALID_KEY;
            case FORBIDDEN -> MessageError.TARIFF_FORBIDDEN;
            case TOO_MANY_REQUESTS -> MessageError.RATE_LIMITED;
            default -> MessageError.SERVER_STATUS + status;
        };
    }

    private SyncOutcome outcome(boolean success, Integer status, String message) {
        return outcome(success, status, message, null, null);
    }

    private SyncOutcome outcome(boolean success, Integer status, String message,
                                Integer updatedCount, Instant scanTimestamp) {
        return new SyncOutcome(displayName, success, status, message, Instant.now(), updatedCount, scanTimestamp);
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
