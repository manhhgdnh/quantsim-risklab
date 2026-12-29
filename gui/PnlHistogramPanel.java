package gui;

import java.awt.Color;
import java.awt.Graphics;
import java.util.Arrays;
import java.util.Locale;
import javax.swing.JPanel;

final class PnlHistogramPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private transient Bins bins;

    void setBins(Bins bins) {
        this.bins = bins;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (bins == null || getWidth() < 160 || getHeight() < 100) {
            return;
        }

        int left = 60;
        int right = getWidth() - 70;
        int top = 36;
        int base = getHeight() - 38;
        int max = Arrays.stream(bins.counts()).max().orElse(1);
        int n = bins.counts().length;

        g.setColor(Color.DARK_GRAY);
        g.drawString("Distribution du P&L (u.m.) — effectifs", left, 20);
        for (int i = 0; i < n; i++) {
            int x = left + (right - left) * i / n;
            int nextX = left + (right - left) * (i + 1) / n;
            int height = (int) Math.round((base - top) * (bins.counts()[i] / (double) max));
            g.setColor(new Color(48, 101, 161));
            g.fillRect(x, base - height, Math.max(1, nextX - x - 1), height);
        }

        int zero = left + (int) Math.round((right - left) * -bins.low() / (bins.high() - bins.low()));
        g.setColor(Color.DARK_GRAY);
        g.drawLine(left, base, right, base);
        g.drawLine(left, top, left, base);
        g.drawLine(zero, top, zero, base);
        g.drawString(String.valueOf(max), 6, top + 5);
        g.drawString("0", 40, base + 5);
        g.drawString(String.format(Locale.FRANCE, "%.4g", bins.low() * bins.scale()), left, base + 20);
        g.drawString(String.format(Locale.FRANCE, "%.4g", bins.high() * bins.scale()), right - 22, base + 20);
        g.drawString("Total : " + bins.total(), left, base + 35);
    }

    record Bins(double low, double high, double scale, int[] counts, int total) {
        static Bins from(double[] pnl) {
            double low = 0;
            double high = 0;
            for (double value : pnl) {
                low = Math.min(low, value);
                high = Math.max(high, value);
            }

            double scale = Math.max(Math.abs(low), high);
            if (scale == 0) {
                scale = 1;
                low = -1;
                high = 1;
            }
            low /= scale;
            high /= scale;

            int[] counts = new int[30];
            for (double value : pnl) {
                int index = (int) ((value / scale - low) / (high - low) * counts.length);
                counts[Math.max(0, Math.min(index, counts.length - 1))]++;
            }
            return new Bins(low, high, scale, counts, pnl.length);
        }
    }
}