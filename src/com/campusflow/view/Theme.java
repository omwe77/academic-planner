package com.campusflow.view;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.UIManager;
import javax.swing.border.Border;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.util.Arrays;

/**
 * Design tokens and small styling helpers.
 *
 * <p>All colours below are the validated pairs from the master plan, so every
 * combination used in the application has a measured WCAG contrast ratio. Status
 * is never communicated by colour alone: each status also carries a text label.</p>
 */
public final class Theme {

    public static final Color PRIMARY = new Color(0x25, 0x63, 0xEB);
    public static final Color PRIMARY_DARK = new Color(0x1D, 0x4E, 0xD8);
    public static final Color PRIMARY_CONTAINER = new Color(0xEF, 0xF6, 0xFF);
    public static final Color NAVY = new Color(0x17, 0x25, 0x54);
    public static final Color BACKGROUND = new Color(0xF4, 0xF6, 0xFA);
    public static final Color SURFACE = Color.WHITE;
    public static final Color SURFACE_SUBTLE = new Color(0xF1, 0xF5, 0xF9);
    public static final Color TEXT = new Color(0x17, 0x20, 0x33);
    public static final Color SECONDARY = new Color(0x47, 0x55, 0x69);
    public static final Color MUTED = new Color(0x62, 0x71, 0x88);
    public static final Color BORDER = new Color(0xE2, 0xE8, 0xF0);
    public static final Color BORDER_STRONG = new Color(0xCB, 0xD5, 0xE1);
    public static final Color SUCCESS = new Color(0x0F, 0x9D, 0x8A);
    public static final Color SUCCESS_CONTAINER = new Color(0xEC, 0xFD, 0xF9);
    public static final Color WARNING = new Color(0xE5, 0xA0, 0x00);
    public static final Color WARNING_TEXT = new Color(0x8A, 0x5A, 0x00);
    public static final Color WARNING_CONTAINER = new Color(0xFE, 0xF7, 0xE0);
    public static final Color ERROR = new Color(0xDC, 0x4C, 0x4C);
    public static final Color ERROR_CONTAINER = new Color(0xFE, 0xF2, 0xF2);
    public static final Color PURPLE = new Color(0x76, 0x64, 0xC8);
    public static final Color PURPLE_CONTAINER = new Color(0xF3, 0xF1, 0xFC);

    public static final int GAP = 8;
    public static final int PAD = 16;
    public static final int RADIUS = 6;

    private static final String FONT_FAMILY = pickFontFamily();
    private static final String MONO_FAMILY = pickMonoFamily();

    private Theme() {
        // utility class
    }

    /** Uses Segoe UI where available and falls back to the logical SansSerif font. */
    private static String pickFontFamily() {
        String[] available = GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getAvailableFontFamilyNames();
        return Arrays.asList(available).contains("Segoe UI") ? "Segoe UI" : Font.SANS_SERIF;
    }

    private static String pickMonoFamily() {
        String[] available = GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getAvailableFontFamilyNames();
        return Arrays.asList(available).contains("Consolas") ? "Consolas" : Font.MONOSPACED;
    }

    public static Font mono() {
        return new Font(MONO_FAMILY, Font.PLAIN, 12);
    }

    public static Font h1() {
        return new Font(FONT_FAMILY, Font.BOLD, 22);
    }

    public static Font h2() {
        return new Font(FONT_FAMILY, Font.BOLD, 18);
    }

    public static Font body() {
        return new Font(FONT_FAMILY, Font.PLAIN, 13);
    }

    public static Font bodyBold() {
        return new Font(FONT_FAMILY, Font.BOLD, 13);
    }

    public static Font caption() {
        return new Font(FONT_FAMILY, Font.PLAIN, 11);
    }

    public static Font metric() {
        return new Font(FONT_FAMILY, Font.BOLD, 26);
    }

    /** Applies a light, high-contrast look to the whole application. */
    public static void install() {
        UIManager.put("Panel.background", BACKGROUND);
        UIManager.put("OptionPane.background", SURFACE);
        UIManager.put("OptionPane.messageFont", body());
        UIManager.put("Label.font", body());
        UIManager.put("Label.foreground", TEXT);
        UIManager.put("Button.font", body());
        UIManager.put("TextField.font", body());
        UIManager.put("ComboBox.font", body());
        UIManager.put("Table.font", body());
        UIManager.put("Table.rowHeight", 28);
        UIManager.put("Table.gridColor", BORDER);
        UIManager.put("Table.selectionBackground", new Color(0xDB, 0xEA, 0xFE));
        UIManager.put("Table.selectionForeground", TEXT);
        UIManager.put("TableHeader.font", bodyBold());
        UIManager.put("TableHeader.background", SURFACE);
        UIManager.put("TableHeader.foreground", SECONDARY);
        UIManager.put("List.font", body());
        UIManager.put("TabbedPane.font", body());
        UIManager.put("TitledBorder.font", bodyBold());
    }

    public static JLabel heading(String text) {
        JLabel label = new JLabel(text);
        label.setFont(h1());
        label.setForeground(TEXT);
        return label;
    }

    public static JLabel subheading(String text) {
        JLabel label = new JLabel(text);
        label.setFont(body());
        label.setForeground(SECONDARY);
        return label;
    }

    public static JLabel caption(String text) {
        JLabel label = new JLabel(text);
        label.setFont(caption());
        label.setForeground(SECONDARY);
        return label;
    }

    /** A white rounded-looking surface card with a hairline border. */
    public static JPanel card() {
        JPanel panel = new JPanel();
        panel.setBackground(SURFACE);
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(PAD, PAD, PAD, PAD)));
        return panel;
    }

    public static Border sectionBorder(String title) {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createTitledBorder(BorderFactory.createLineBorder(BORDER), title),
                BorderFactory.createEmptyBorder(4, 8, 8, 8));
    }

    /**
     * Primary action button.
     *
     * <p>Painted by {@link FlatButton} rather than the look and feel, because the
     * Windows L&amp;F ignores a JButton's background colour, which would otherwise
     * leave white text on a white button.</p>
     */
    public static JButton primaryButton(String text) {
        FlatButton button = new FlatButton(text, PRIMARY, Color.WHITE);
        button.setFont(bodyBold());
        button.setBorder(BorderFactory.createEmptyBorder(9, 16, 9, 16));
        return button;
    }

    /** A button that paints its own solid background so colour is guaranteed. */
    private static final class FlatButton extends JButton {
        private final Color fill;

        FlatButton(String text, Color fill, Color foreground) {
            super(text);
            this.fill = fill;
            setForeground(foreground);
            setContentAreaFilled(false);
            setFocusPainted(false);
            setOpaque(false);
            setBorderPainted(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        @Override
        protected void paintComponent(java.awt.Graphics graphics) {
            java.awt.Graphics2D g2 = (java.awt.Graphics2D) graphics.create();
            try {
                g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,
                        java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(getModel().isRollover() ? PRIMARY_DARK : fill);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
                if (!isEnabled()) {
                    g2.setColor(new Color(255, 255, 255, 90));
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
                }
            } finally {
                g2.dispose();
            }
            super.paintComponent(graphics);
        }
    }

    /** Secondary action button with subtle hover feedback. */
    public static JButton secondaryButton(String text) {
        JButton button = new JButton(text);
        button.setFont(body());
        button.setBackground(SURFACE);
        button.setForeground(TEXT);
        button.setFocusPainted(false);
        button.setOpaque(true);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        Border normal = BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER_STRONG),
                BorderFactory.createEmptyBorder(7, 12, 7, 12));
        Border hover = BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(PRIMARY),
                BorderFactory.createEmptyBorder(7, 12, 7, 12));
        button.setBorder(normal);
        button.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseEntered(java.awt.event.MouseEvent e) {
                if (button.isEnabled()) {
                    button.setBackground(SURFACE_SUBTLE);
                    button.setBorder(hover);
                }
            }

            @Override
            public void mouseExited(java.awt.event.MouseEvent e) {
                button.setBackground(SURFACE);
                button.setBorder(normal);
            }
        });
        return button;
    }

    /** Small pill badge for roles, counts, and status tags. */
    public static JLabel badge(String text, Color bg, Color fg, Color borderColor) {
        JLabel label = new JLabel(text);
        label.setFont(caption());
        label.setOpaque(true);
        label.setBackground(bg);
        label.setForeground(fg);
        label.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(borderColor),
                BorderFactory.createEmptyBorder(3, 8, 3, 8)));
        return label;
    }

    /** Danger action button, always accompanied by a confirmation dialog. */
    public static JButton dangerButton(String text) {
        JButton button = secondaryButton(text);
        button.setForeground(ERROR);
        return button;
    }

    /** Colour used for a status label. */
    public static Color statusColour(String statusLabel) {
        if (statusLabel.startsWith("Submitted")) {
            return SUCCESS;
        }
        if (statusLabel.startsWith("In progress")) {
            return PRIMARY;
        }
        return SECONDARY;
    }

    /** Colour used for a due-date label. */
    public static Color dueColour(boolean overdue, boolean dueSoon) {
        if (overdue) {
            return ERROR;
        }
        return dueSoon ? WARNING : SECONDARY;
    }

    /** Adds consistent padding around a component. */
    public static <T extends JComponent> T padded(T component, int top, int left, int bottom, int right) {
        component.setBorder(BorderFactory.createEmptyBorder(top, left, bottom, right));
        return component;
    }
}
