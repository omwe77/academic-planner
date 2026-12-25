package com.academicplanner.view.charts;

import com.academicplanner.view.Theme;

import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Interactive 2D Swing Vertical Bar / Grouped Bar Chart rendered with {@link Graphics2D}.
 * Draws Y-axis gridlines, axis labels, legend, hover tooltips, and optional click callbacks.
 */
public class BarChartPanel extends JPanel {

    public static final class Category {
        public final String label;
        public final double primaryValue;
        public final double secondaryValue;
        public final String unit;

        public Category(String label, double primaryValue, double secondaryValue, String unit) {
            this.label = label;
            this.primaryValue = primaryValue;
            this.secondaryValue = secondaryValue;
            this.unit = unit == null ? "" : unit;
        }
    }

    private List<Category> categories = new ArrayList<>();
    private String primarySeriesName = "Series 1";
    private String secondarySeriesName;
    private Color primaryColor = Theme.PRIMARY;
    private Color secondaryColor = Theme.PURPLE;
    private boolean grouped;

    private final List<Rectangle> barBounds = new ArrayList<>();
    private final List<String> barTooltips = new ArrayList<>();
    private final List<String> barKeys = new ArrayList<>();
    private int hoveredBar = -1;
    private Consumer<String> onBarClick;

    public BarChartPanel() {
        setOpaque(false);
        setPreferredSize(new Dimension(420, 210));
        setToolTipText("");

        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                int hit = hitTest(e.getPoint());
                if (hit != hoveredBar) {
                    hoveredBar = hit;
                    setCursor(Cursor.getPredefinedCursor(hit >= 0 && onBarClick != null
                            ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
                    repaint();
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                if (hoveredBar != -1) {
                    hoveredBar = -1;
                    setCursor(Cursor.getDefaultCursor());
                    repaint();
                }
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                int hit = hitTest(e.getPoint());
                if (hit >= 0 && onBarClick != null) {
                    onBarClick.accept(barKeys.get(hit));
                }
            }
        };
        addMouseMotionListener(mouse);
        addMouseListener(mouse);
    }

    public void setSingleSeriesData(String seriesName, Color color, List<Category> categories) {
        this.primarySeriesName = seriesName;
        this.secondarySeriesName = null;
        this.primaryColor = color;
        this.grouped = false;
        this.categories = categories == null ? new ArrayList<>() : new ArrayList<>(categories);
        this.hoveredBar = -1;
        repaint();
    }

    public void setGroupedData(String primaryName, Color primaryColor,
                               String secondaryName, Color secondaryColor,
                               List<Category> categories) {
        this.primarySeriesName = primaryName;
        this.primaryColor = primaryColor;
        this.secondarySeriesName = secondaryName;
        this.secondaryColor = secondaryColor;
        this.grouped = true;
        this.categories = categories == null ? new ArrayList<>() : new ArrayList<>(categories);
        this.hoveredBar = -1;
        repaint();
    }

    public void setOnBarClick(Consumer<String> onBarClick) {
        this.onBarClick = onBarClick;
    }

    @Override
    public String getToolTipText(MouseEvent event) {
        int hit = hitTest(event.getPoint());
        return hit >= 0 && hit < barTooltips.size() ? barTooltips.get(hit) : null;
    }

    private int hitTest(Point p) {
        for (int i = 0; i < barBounds.size(); i++) {
            if (barBounds.get(i).contains(p)) {
                return i;
            }
        }
        return -1;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        barBounds.clear();
        barTooltips.clear();
        barKeys.clear();

        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            if (categories.isEmpty()) {
                g2.setFont(Theme.body());
                g2.setColor(Theme.MUTED);
                g2.drawString("No data available to plot.", 20, getHeight() / 2);
                return;
            }

            int padLeft = 40;
            int padRight = 16;
            int padTop = 26;
            int padBottom = 34;
            int chartW = Math.max(80, getWidth() - padLeft - padRight);
            int chartH = Math.max(60, getHeight() - padTop - padBottom);
            int baseY = padTop + chartH;

            // Legend at top right
            int lx = padLeft;
            g2.setFont(Theme.caption());
            g2.setColor(primaryColor);
            g2.fillRoundRect(lx, 6, 10, 10, 2, 2);
            g2.setColor(Theme.SECONDARY);
            g2.drawString(primarySeriesName, lx + 14, 15);
            if (grouped && secondarySeriesName != null) {
                int sx = lx + 14 + g2.getFontMetrics().stringWidth(primarySeriesName) + 18;
                g2.setColor(secondaryColor);
                g2.fillRoundRect(sx, 6, 10, 10, 2, 2);
                g2.setColor(Theme.SECONDARY);
                g2.drawString(secondarySeriesName, sx + 14, 15);
            }

            double maxVal = 1.0;
            for (Category c : categories) {
                maxVal = Math.max(maxVal, c.primaryValue);
                if (grouped) {
                    maxVal = Math.max(maxVal, c.secondaryValue);
                }
            }
            double niceMax = Math.ceil(maxVal / 2.0) * 2.0;
            if (niceMax < 2.0) {
                niceMax = 2.0;
            }

            // Gridlines
            g2.setFont(Theme.mono());
            FontMetrics mfm = g2.getFontMetrics();
            int steps = 4;
            for (int i = 0; i <= steps; i++) {
                double val = niceMax * i / steps;
                int y = (int) Math.round(baseY - (val / niceMax) * chartH);
                g2.setColor(Theme.BORDER);
                g2.drawLine(padLeft, y, padLeft + chartW, y);
                String tick = val == Math.floor(val) ? String.valueOf((int) val) : String.format("%.1f", val);
                g2.setColor(Theme.MUTED);
                g2.drawString(tick, padLeft - mfm.stringWidth(tick) - 6, y + 4);
            }

            int n = categories.size();
            double slotW = (double) chartW / n;
            FontMetrics lfm = g2.getFontMetrics(Theme.caption());

            for (int i = 0; i < n; i++) {
                Category c = categories.get(i);
                int centerX = (int) Math.round(padLeft + i * slotW + slotW / 2.0);
                if (grouped) {
                    int barW = Math.max(10, Math.min(24, (int) (slotW * 0.28)));
                    drawBar(g2, centerX - barW - 2, baseY, barW, chartH, niceMax,
                            c.primaryValue, primaryColor, c.label,
                            c.label + " · " + primarySeriesName + ": " + formatVal(c.primaryValue, c.unit));
                    drawBar(g2, centerX + 2, baseY, barW, chartH, niceMax,
                            c.secondaryValue, secondaryColor, c.label,
                            c.label + " · " + secondarySeriesName + ": " + formatVal(c.secondaryValue, c.unit));
                } else {
                    int barW = Math.max(14, Math.min(34, (int) (slotW * 0.45)));
                    drawBar(g2, centerX - barW / 2, baseY, barW, chartH, niceMax,
                            c.primaryValue, primaryColor, c.label,
                            c.label + ": " + formatVal(c.primaryValue, c.unit));
                }

                g2.setFont(Theme.caption());
                g2.setColor(Theme.SECONDARY);
                String lbl = c.label.length() > 10 ? c.label.substring(0, 9) + "…" : c.label;
                g2.drawString(lbl, centerX - lfm.stringWidth(lbl) / 2, baseY + 18);
            }
        } finally {
            g2.dispose();
        }
    }

    private void drawBar(Graphics2D g2, int x, int baseY, int barW, int chartH, double niceMax,
                         double value, Color color, String key, String tooltip) {
        int barH = value <= 0 ? 0 : Math.max(3, (int) Math.round((value / niceMax) * chartH));
        int y = baseY - barH;
        int idx = barBounds.size();
        Rectangle rect = new Rectangle(x, Math.min(y, baseY - 4), barW, Math.max(4, barH));
        barBounds.add(rect);
        barTooltips.add(tooltip);
        barKeys.add(key);

        Color fill = (idx == hoveredBar) ? color.darker() : color;
        g2.setColor(fill);
        if (barH > 0) {
            g2.fillRoundRect(x, y, barW, barH, 4, 4);
        }
    }

    private static String formatVal(double v, String unit) {
        String num = v == Math.floor(v) ? String.valueOf((int) v) : String.format("%.1f", v);
        return unit.isEmpty() ? num : num + " " + unit;
    }
}
