package ru.namibios;

import javax.swing.border.Border;
import java.awt.Color;
import java.awt.Font;

/**
 * All visual decisions of the client window in one place. Adding another look means implementing
 * this interface and installing it with {@link ThemeManager#switchTo(UiTheme)}; no Swing class needs
 * to know which theme is active.
 */
public interface UiTheme {

    String name();

    /** Applies look-and-feel defaults once, before any component is created. */
    void install();

    Color windowBackground();

    Color fieldBackground();

    Color textColor();

    Color borderColor();

    Color accentColor();

    /** Text colour for controls filled with {@link #accentColor()}, e.g. the primary button. */
    Color onAccentColor();

    Color sectionTitleColor();

    Font uiFont();

    Font logFont();

    /** A flat border with a caption on top, used for the settings and log sections. */
    Border sectionBorder(String title);
}
