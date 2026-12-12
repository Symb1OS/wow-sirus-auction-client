package ru.namibios;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SyncLogMessageTest {

    @Test
    void result_tellsUserThatDuplicateFileWasAlreadySynchronized() {
        SyncOutcome duplicate = new SyncOutcome("Цены", true, 409, null, Instant.now());

        String result = MainFrame.result(duplicate);

        assertTrue(result.contains("уже синхронизирован"), result);
        assertTrue(result.contains("Auctionator"), result);
        assertTrue(result.contains("релог"), result);
    }

    @Test
    void result_usesThePlainSuccessMessage_whenStatusIsMissing() {
        SyncOutcome success = new SyncOutcome("Цены", true, null, null, Instant.now());

        String result = MainFrame.result(success);

        assertTrue(result.contains(MessageError.SYNC_SUCCESS), result);
    }

    @Test
    void result_usesThePlainSuccessMessage_forHttp200() {
        SyncOutcome success = new SyncOutcome("Цены", true, 200, null, Instant.now());

        String result = MainFrame.result(success);

        assertTrue(result.contains(MessageError.SYNC_SUCCESS), result);
        assertFalse(result.contains("релог"), result);
    }

    @Test
    void result_keepsTheFailurePrefix_whenTheSyncFailed() {
        SyncOutcome failure = new SyncOutcome("Цены", false, 500, "сервер вернул код 500", Instant.now());

        String result = MainFrame.result(failure);

        assertTrue(result.startsWith(MessageError.SYNC_FAILURE_PREFIX), result);
        assertFalse(result.contains("релог"), result);
    }
}
