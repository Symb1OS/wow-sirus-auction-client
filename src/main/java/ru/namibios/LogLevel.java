package ru.namibios;

import java.awt.Color;

/**
 * The kind of message shown in the status log, which decides its colour in the window.
 * {@link #SYSTEM} keeps the default text colour: it reports what the client did, not an outcome.
 */
public enum LogLevel {

    SYSTEM(null),
    SUCCESS(new Color(0, 128, 0)),
    // Dark enough to clear WCAG AA contrast (4.5:1) on the white text-pane background.
    ATTENTION(new Color(166, 95, 0)),
    ERROR(new Color(190, 30, 30));

    private final Color color;

    LogLevel(Color color) {
        this.color = color;
    }

    /** Null means "keep the text area's default colour". */
    public Color color() {
        return color;
    }
}
