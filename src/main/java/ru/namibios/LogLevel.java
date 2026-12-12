package ru.namibios;

import java.awt.Color;

/**
 * The kind of message shown in the status log, which decides its colour in the window.
 * {@link #SYSTEM} keeps the default text colour: it reports what the client did, not an outcome.
 */
public enum LogLevel {

    SYSTEM(null),
    // Semantic status palette (Material Design 3 / Tailwind tones 700): a coherent green/amber/red
    // triad with matched weight and at least 4.5:1 contrast on the white log background.
    SUCCESS(new Color(25, 135, 84)),      // green 700
    ATTENTION(new Color(180, 83, 9)),     // amber 700 - conventional warning/attention hue
    ERROR(new Color(190, 18, 60));        // rose 700

    private final Color color;

    LogLevel(Color color) {
        this.color = color;
    }

    /** Null means "keep the text area's default colour". */
    public Color color() {
        return color;
    }
}
