package ru.namibios;

import org.junit.jupiter.api.Test;

import javax.swing.text.StyleConstants;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

    @Test
    void logLevel_marksASuccessfulSync_asSuccess() {
        assertEquals(LogLevel.SUCCESS, MainFrame.logLevel(new SyncOutcome("Цены", true, 200, null, Instant.now())));
    }

    @Test
    void logLevel_marksADuplicate_asAttention() {
        assertEquals(LogLevel.ATTENTION, MainFrame.logLevel(new SyncOutcome("Цены", true, 409, null, Instant.now())));
    }

    @Test
    void logLevel_marksRateLimiting_asAttention() {
        // 429 is a failure outcome, but a temporary "slow down" hint, not a broken configuration.
        assertEquals(LogLevel.ATTENTION, MainFrame.logLevel(new SyncOutcome("Цены", false, 429, null, Instant.now())));
    }

    @Test
    void attributes_carriesTheLevelColour_intoTheDocument() {
        assertEquals(LogLevel.ATTENTION.color(),
                StyleConstants.getForeground(MainFrame.attributes(LogLevel.ATTENTION)));
        assertEquals(LogLevel.SUCCESS.color(),
                StyleConstants.getForeground(MainFrame.attributes(LogLevel.SUCCESS)));
        assertEquals(LogLevel.ERROR.color(),
                StyleConstants.getForeground(MainFrame.attributes(LogLevel.ERROR)));
    }

    @Test
    void attributes_leavesTheDefaultForeground_forSystemMessages() {
        // getForeground() reports black for an absent attribute, so check the attribute itself:
        // an absent one lets the text pane keep its default colour.
        assertFalse(MainFrame.attributes(LogLevel.SYSTEM).isDefined(StyleConstants.Foreground));
        assertFalse(MainFrame.attributes(null).isDefined(StyleConstants.Foreground));
    }

    @Test
    void logLevel_marksOtherFailures_asError() {
        assertEquals(LogLevel.ERROR, MainFrame.logLevel(new SyncOutcome("Цены", false, 500, null, Instant.now())));
    }
}
