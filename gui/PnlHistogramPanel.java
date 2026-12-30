package gui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.text.NumberFormat;
import java.util.Arrays;
import java.util.Locale;
import javax.swing.JPanel;

final class PnlHistogramPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final int BIN_COUNT = 30;

    private static final Color INK = UiStyle.INK;
    private static final Color BARS = UiStyle.BARS;
    private static final Color LOSSES = UiStyle.LOSSES;
    private static final Color GRID = UiStyle.BORDER;
    private static final Color VAR_95 = UiStyle.AMBER;
    private static final Color VAR_99 = UiStyle.RED;

    private final NumberFormat integers =
            NumberFormat.getIntegerInstance(Locale.FRANCE);

    private transient Bins bins;
    private double var95;
    private double var99;

    PnlHistogramPanel() {
        setBackground(Color.WHITE);
    }

    void setBins(Bins bins, double var95, double var99) {
        this.bins = bins;
        this.var95 = var95;
        this.var99 = var99;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);

        if (bins == null) {
            return;
        }

        Graphics2D g = (Graphics2D) graphics.create();

        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);

            g.setColor(INK);

            if (getWidth() < 340 || getHeight() < 210) {
                g.drawString("Agrandissez la fenêtre.", 12, 22);
                return;
            }

            Rectangle plot = new Rectangle(
                    76, 72, getWidth() - 116, getHeight() - 124);

            int peak = Arrays.stream(bins.counts()).max().orElse(1);
            int step = (int) Math.ceil(
                    niceStep(Math.max(1.0, peak / 5.0)));

            int ceiling = ((peak + step - 1) / step) * step;

            drawHeader(g);
            drawGrid(g, plot, step, ceiling);
            drawBars(g, plot, ceiling);
            drawXAxis(g, plot);
            drawMarkers(g, plot);

        } finally {
            g.dispose();
        }
    }

    private void drawHeader(Graphics2D g) {
        g.setFont(getFont().deriveFont(Font.BOLD, 14f));
        g.drawString("Distribution du P&L", 16, 22);

        g.setFont(getFont().deriveFont(Font.PLAIN, 12f));

        String total = integers.format(bins.total())
                + (bins.total() == 1 ? " scénario" : " scénarios");

        g.drawString(total,
                getWidth() - 16 - g.getFontMetrics().stringWidth(total),
                22);
    }

    private void drawGrid(Graphics2D g, Rectangle p,
                          int step, int ceiling) {

        g.setColor(LOSSES);
        g.fillRect(p.x, p.y, xPosition(p, 0) - p.x, p.height);

        g.setColor(INK);
        g.drawString("Effectifs", 12, p.y - 8);

        for (int value = 0; value <= ceiling; value += step) {
            double ratio = value / (double) ceiling;
            int y = p.y + p.height
                    - (int) Math.round(p.height * ratio);

            g.setColor(GRID);
            g.drawLine(p.x, y, p.x + p.width, y);

            g.setColor(INK);
            String label = integers.format(value);

            g.drawString(label,
                    p.x - 8 - g.getFontMetrics().stringWidth(label),
                    y + 4);
        }
    }

    private void drawBars(Graphics2D g, Rectangle p, int ceiling) {
        int[] counts = bins.counts();

        g.setColor(BARS);

        for (int i = 0; i < counts.length; i++) {
            if (counts[i] == 0) {
                continue;
            }

            int left = p.x + p.width * i / counts.length;
            int right = p.x + p.width * (i + 1) / counts.length;

            double ratio = counts[i] / (double) ceiling;
            int height = Math.max(
                    1, (int) Math.round(p.height * ratio));

            g.fillRect(left, p.y + p.height - height,
                    right - left - 1, height);
        }
    }

    private void drawXAxis(Graphics2D g, Rectangle p) {
        int base = p.y + p.height;
        int zero = xPosition(p, 0);

        g.setColor(INK);
        g.drawLine(p.x, p.y, p.x, base);
        g.drawLine(p.x, base, p.x + p.width, base);
        g.drawLine(zero, p.y, zero, base);

        // Les graduations sont des multiples du pas, dont zéro.
        int intervals = Math.max(3, p.width / 90);
        double span = bins.high() - bins.low();

        double step = niceStep(span / intervals * bins.scale());
        double delta = Math.min(1.0, step / bins.scale());

        int first = (int) Math.ceil(bins.low() / delta);
        int last = (int) Math.floor(bins.high() / delta);

        NumberFormat numbers =
                NumberFormat.getNumberInstance(Locale.FRANCE);

        numbers.setMaximumFractionDigits(5);
        var fm = g.getFontMetrics();

        for (int i = first; i <= last; i++) {
            double position = i * delta;
            double value = position * bins.scale();
            int x = xPosition(p, position);

            String text = numbers.format(value);

            if (value != 0
                    && (Math.abs(value) < 0.001
                    || Math.abs(value) >= 1e7)) {

                text = String.format(Locale.FRANCE, "%.2e", value);
            }

            g.drawLine(x, base, x, base + 4);
            g.drawString(text,
                    x - fm.stringWidth(text) / 2,
                    base + 19);
        }

        String label = "P&L (u.m.)";

        g.drawString(label,
                p.x + (p.width - fm.stringWidth(label)) / 2,
                base + 39);
    }

    private void drawMarkers(Graphics2D g, Rectangle p) {
        g.setColor(LOSSES);
        g.fillRect(16, 35, 20, 10);

        g.setColor(INK);
        g.drawRect(16, 35, 20, 10);
        g.drawString("Pertes", 42, 45);

        // La VaR est calculée sur la perte L = -P&L.
        int x95 = xPosition(p, -var95 / bins.scale());
        int x99 = xPosition(p, -var99 / bins.scale());

        if (x95 == x99) {
            drawThreshold(g, p, x95, 105,
                    "−VaR 95 % et 99 %", VAR_99, 5f);
        } else {
            drawThreshold(g, p, x95, 105,
                    "−VaR 95 %", VAR_95, 8f);

            drawThreshold(g, p, x99, 220,
                    "−VaR 99 %", VAR_99, 2f);
        }
    }

    private static void drawThreshold(
            Graphics2D g, Rectangle p, int x, int legendX,
            String label, Color color, float dash) {

        var previous = g.getStroke();

        g.setStroke(new BasicStroke(
                2f, BasicStroke.CAP_BUTT,
                BasicStroke.JOIN_MITER, 10f,
                new float[]{dash, 4f}, 0f));

        g.setColor(color);
        g.drawLine(x, p.y, x, p.y + p.height);
        g.drawLine(legendX, 40, legendX + 24, 40);

        g.setStroke(previous);
        g.setColor(INK);
        g.drawString(label, legendX + 29, 45);
    }

    private int xPosition(Rectangle p, double normalized) {
        double ratio = (normalized - bins.low())
                / (bins.high() - bins.low());

        return p.x + (int) Math.round(p.width * ratio);
    }

    private static double niceStep(double target) {
        if (target == 0) {
            return Double.MIN_VALUE;
        }

        double unit = Math.pow(
                10, Math.floor(Math.log10(target)));

        for (double factor : new double[]{1, 2, 2.5, 5, 10}) {
            double step = factor * unit;

            if (step >= target && Double.isFinite(step)) {
                return step;
            }
        }

        return target;
    }

    record Bins(double low, double high, double scale,
                int[] counts, int total) {

        static Bins from(double[] pnl) {
            if (pnl.length == 0) {
                throw new IllegalArgumentException(
                        "La série de P&L est vide.");
            }

            double low = 0;
            double high = 0;

            for (double value : pnl) {
                low = Math.min(low, value);
                high = Math.max(high, value);
            }

            // Normalisation avant la soustraction pour éviter un débordement.
            double scale = Math.max(-low, high);

            if (scale == 0) {
                scale = 1;
                low = -1;
                high = 1;
            }

            low /= scale;
            high /= scale;

            int[] counts = new int[BIN_COUNT];

            for (double value : pnl) {
                double position = (value / scale - low)
                        / (high - low);

                int index = (int) (position * BIN_COUNT);

                counts[Math.min(index, BIN_COUNT - 1)]++;
            }

            return new Bins(low, high, scale, counts, pnl.length);
        }
    }
}