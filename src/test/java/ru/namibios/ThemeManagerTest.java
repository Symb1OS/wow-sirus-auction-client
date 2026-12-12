package ru.namibios;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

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
}
