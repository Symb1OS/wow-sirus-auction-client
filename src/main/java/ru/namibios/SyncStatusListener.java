package ru.namibios;

/**
 * Receives the result of every synchronization attempt.
 *
 * Implementations are called from the scheduler threads, so they must not touch Swing directly.
 */
@FunctionalInterface
public interface SyncStatusListener {

    void onSync(SyncOutcome outcome);
}
