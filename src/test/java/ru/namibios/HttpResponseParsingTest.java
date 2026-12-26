package ru.namibios;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HttpResponseParsingTest {

    @Test
    void parsesIsoTimestampAndAllFields() {
        SyncResponse response = HttpService.parsePriceResponse(
                "{\"success\":true,\"updatedCount\":5,\"scanTimestamp\":\"2026-12-26T05:40:50Z\"}");

        assertNotNull(response);
        assertTrue(response.success());
        assertEquals(5, response.updatedCount());
        assertEquals(Instant.parse("2026-12-26T05:40:50Z"), response.scanTimestamp());
    }

    @Test
    void parsesFractionalSecondsAndIgnoresUnknownFields() {
        SyncResponse response = HttpService.parsePriceResponse(
                "{\"success\":true,\"updatedCount\":1,\"scanTimestamp\":\"2026-12-26T05:40:50.123Z\",\"extra\":42}");

        assertNotNull(response);
        assertEquals(Instant.parse("2026-12-26T05:40:50.123Z"), response.scanTimestamp());
    }

    @Test
    void missingScanTimestamp_leavesItNull() {
        SyncResponse response = HttpService.parsePriceResponse(
                "{\"success\":true,\"updatedCount\":0}");

        assertNotNull(response);
        assertEquals(0, response.updatedCount());
        assertNull(response.scanTimestamp());
    }

    @Test
    void errorJson_parsesMessageWithoutCount() {
        SyncResponse response = HttpService.parsePriceResponse(
                "{\"success\":false,\"message\":\"Invalid or missing synchronization key\"}");

        assertNotNull(response);
        assertFalse(response.success());
        assertEquals("Invalid or missing synchronization key", response.message());
        assertNull(response.updatedCount());
    }

    @Test
    void plainTextBody_returnsNullForFallback() {
        assertNull(HttpService.parsePriceResponse("price synchronization completed"));
    }

    @Test
    void emptyOrNullBody_returnsNullForFallback() {
        assertNull(HttpService.parsePriceResponse(""));
        assertNull(HttpService.parsePriceResponse(null));
    }

    @Test
    void jsonNull_returnsNullForFallback() {
        assertNull(HttpService.parsePriceResponse("null"));
    }
}
