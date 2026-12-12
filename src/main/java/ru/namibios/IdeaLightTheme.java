package ru.namibios;

import javax.swing.BorderFactory;
import javax.swing.UIManager;
import javax.swing.border.Border;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;

/** The IDEA Light look: near-white backgrounds, thin grey borders and a small blue accent. */
public final class IdeaLightTheme implements UiTheme {

    public static final IdeaLightTheme INSTANCE = new IdeaLightTheme();

    private static final Color WINDOW_BACKGROUND = new Color(250, 250, 250);
    private static final Color FIELD_BACKGROUND = new Color(255, 255, 255);
    private static final Color TEXT = new Color(60, 60, 60);
    // Field outlines need 3:1 against white (WCAG SC 1.4.11); decorative section rules do not.
    private static final Color BORDER = new Color(140, 140, 140);
    private static final Color SECTION_LINE = new Color(201, 201, 201);
    // Dark enough for white button text to clear WCAG AA (4.5:1), unlike IDEA's lighter blue.
    private static final Color ACCENT = new Color(47, 111, 208);
    private static final Color SECTION_TITLE = new Color(104, 104, 104);

    private static final Font UI_FONT = new Font(Font.DIALOG, Font.PLAIN, 13);
    private static final Font LOG_FONT = new Font(Font.MONOSPACED, Font.PLAIN, 13);

    private IdeaLightTheme() {
    }

    @Override
    public String name() {
        return "IntelliJ IDEA Light";
    }

    @Override
    public void install() {
        // Keys the platform L&F honours; the rest is applied explicitly in MainFrame via this theme.
        UIManager.put("Panel.background", WINDOW_BACKGROUND);
        UIManager.put("TextField.background", FIELD_BACKGROUND);
        UIManager.put("TextField.foreground", TEXT);
        UIManager.put("TextArea.background", FIELD_BACKGROUND);
        UIManager.put("TextArea.foreground", TEXT);
        UIManager.put("Button.background", FIELD_BACKGROUND);
        UIManager.put("Button.foreground", TEXT);
        UIManager.put("ComboBox.background", FIELD_BACKGROUND);
        UIManager.put("ComboBox.foreground", TEXT);
        UIManager.put("Label.foreground", TEXT);
        UIManager.put("OptionPane.background", WINDOW_BACKGROUND);
        UIManager.put("TitledBorder.titleColor", SECTION_TITLE);
        UIManager.put("TitledBorder.border", BorderFactory.createLineBorder(SECTION_LINE));
    }

    @Override
    public Color windowBackground() {
        return WINDOW_BACKGROUND;
    }

    @Override
    public Color fieldBackground() {
        return FIELD_BACKGROUND;
    }

    @Override
    public Color textColor() {
        return TEXT;
    }

    @Override
    public Color borderColor() {
        return BORDER;
    }

    @Override
    public Color accentColor() {
        return ACCENT;
    }

    @Override
    public Color onAccentColor() {
        // White on the darkened accent is 4.88:1 - WCAG AA for normal text.
        return Color.WHITE;
    }

    @Override
    public Color sectionTitleColor() {
        return SECTION_TITLE;
    }

    @Override
    public Font uiFont() {
        return UI_FONT;
    }

    @Override
    public Font logFont() {
        return LOG_FONT;
    }

    @Override
    public Border sectionBorder(String title) {
        // IDEA uses a flat caption above a thin rule rather than a heavy engraved TitledBorder.
        return new SectionBorder(title, SECTION_TITLE, UI_FONT, SECTION_LINE);
    }

    /** A caption drawn over a thin horizontal rule, with no 3D etching. */
    private static final class SectionBorder implements Border {

        private final String title;
        private final Color titleColor;
        private final Font font;
        private final Color lineColor;

        SectionBorder(String title, Color titleColor, Font font, Color lineColor) {
            this.title = title;
            this.titleColor = titleColor;
            this.font = font;
            this.lineColor = lineColor;
        }

        @Override
        public void paintBorder(Component c, Graphics g, int x, int y, int width, int height) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setFont(font);
                g2.setColor(titleColor);
                FontMetrics metrics = g2.getFontMetrics();
                int textY = y + Math.min(metrics.getAscent() + 2, height - 2);
                g2.drawString(title, x + 2, textY);
                int lineY = y + Math.min(height - 1, metrics.getHeight() + 2);
                g2.setColor(lineColor);
                g2.drawLine(x, lineY, x + width, lineY);
            } finally {
                g2.dispose();
            }
        }

        @Override
        public Insets getBorderInsets(Component c) {
            return new Insets(20, 2, 4, 2);
        }

        @Override
        public boolean isBorderOpaque() {
            return false;
        }
    }
}
