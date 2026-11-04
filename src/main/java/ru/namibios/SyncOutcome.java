package ru.namibios;

import java.time.Instant;

/**
 * The result of a single synchronization attempt of one stream.
 */
public record SyncOutcome(String name, boolean success, Integer status, String message, Instant at) {
}
