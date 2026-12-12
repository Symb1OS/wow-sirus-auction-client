package ru.namibios;

import org.junit.jupiter.api.Test;

import java.awt.Color;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ThemeManagerTest {

    @Test
    void current_isIdeaLight_byDefault() {
        assertSame(IdeaLightTheme.INSTANCE, ThemeManager.current());
    }

    @Test
    void current_reflectsTheInstalledTheme() {
        ThemeManager.switchTo(IdeaLightTheme.INSTANCE);

        assertEquals("IntelliJ IDEA Light", ThemeManager.current().name());
    }

    @Test
    void onAccentColor_contrastsWithTheAccent() {
        UiTheme theme = ThemeManager.current();

        // WCAG AA for normal text: at least 4.5:1 between the primary button's text and fill.
        double light = relativeLuminance(theme.onAccentColor());
        double dark = relativeLuminance(theme.accentColor());
        double ratio = (Math.max(light, dark) + 0.05) / (Math.min(light, dark) + 0.05);

        assertTrue(ratio >= 4.5, "contrast was " + ratio);
    }

    private static double relativeLuminance(Color color) {
        double[] channels = {color.getRed() / 255.0, color.getGreen() / 255.0, color.getBlue() / 255.0};
        for (int i = 0; i < channels.length; i++) {
            channels[i] = channels[i] <= 0.04045
                    ? channels[i] / 12.92
                    : Math.pow((channels[i] + 0.055) / 1.055, 2.4);
        }
        return 0.2126 * channels[0] + 0.7152 * channels[1] + 0.0722 * channels[2];
    }
}
