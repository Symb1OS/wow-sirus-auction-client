package ru.namibios;

import java.util.Objects;

/**
 * Holds the theme used by the client window. IDEA Light is active until another implementation of
 * {@link UiTheme} is installed, which is the only step needed to add a new look later.
 */
public final class ThemeManager {

    private static volatile UiTheme current = IdeaLightTheme.INSTANCE;

    private ThemeManager() {
    }

    public static UiTheme current() {
        return current;
    }

    /** Installs a theme as the active one and applies its look-and-feel defaults. */
    public static void switchTo(UiTheme theme) {
        Objects.requireNonNull(theme, "theme");
        current = theme;
        theme.install();
    }
}
