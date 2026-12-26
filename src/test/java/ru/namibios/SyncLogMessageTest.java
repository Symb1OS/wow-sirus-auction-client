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
    void result_showsUpdatedCountAndScanTime() {
        Instant now = Instant.parse("2026-12-26T06:40:50Z");
        Instant scan = now.minusSeconds(3600);
        SyncOutcome success = new SyncOutcome("Цены", true, 200, null, now, 5, scan);

        String result = MainFrame.result(success);

        assertTrue(result.contains("обновлено записей: 5"), result);
        assertTrue(result.contains("скан от 26.12 05:40 UTC"), result);
        assertFalse(result.contains("скан старый"), result);
    }

    @Test
    void result_usesNoChangesMessage_whenNothingUpdated() {
        SyncOutcome success = new SyncOutcome("Цены", true, 200, null, Instant.now(),
                0, Instant.now());

        String result = MainFrame.result(success);

        assertTrue(result.contains("данные не изменились, файл принят"), result);
        assertFalse(result.contains("обновлено 0"), result);
    }

    @Test
    void result_warnsAboutStaleScan() {
        Instant now = Instant.parse("2026-12-26T06:40:50Z");
        SyncOutcome success = new SyncOutcome("Цены", true, 200, null, now,
                1, now.minusSeconds(13 * 3600));

        String result = MainFrame.result(success);

        assertTrue(result.contains("скан старый"), result);
        assertTrue(result.contains("/reload"), result);
    }

    @Test
    void result_staleThresholdIsStrict() {
        Instant now = Instant.parse("2026-12-26T06:40:50Z");
        Instant exactBoundary = now.minusSeconds(12 * 3600);
        SyncOutcome boundary = new SyncOutcome("Цены", true, 200, null, now, 1, exactBoundary);
        SyncOutcome justOlder = new SyncOutcome("Цены", true, 200, null, now,
                1, exactBoundary.minusNanos(1));

        assertFalse(MainFrame.result(boundary).contains("скан старый"));
        assertTrue(MainFrame.result(justOlder).contains("скан старый"));
    }

    @Test
    void serverErrorFromJson_isShownAsFailure() {
        SyncOutcome rejected = new SyncOutcome("Цены", false, 200, "Invalid or missing synchronization key",
                Instant.now());

        String result = MainFrame.result(rejected);

        assertTrue(result.startsWith(MessageError.SYNC_FAILURE_PREFIX), result);
        assertTrue(result.contains("Invalid or missing synchronization key"), result);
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
