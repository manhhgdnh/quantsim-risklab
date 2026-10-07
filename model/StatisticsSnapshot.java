package model;

import java.util.List;
import util.Checks;

/** Immutable endpoint moments. Sample variance requires at least two samples. */
public final class StatisticsSnapshot {
    private final long count;
    private final List<String> symbols;
    private final double[] means, m2;

    public StatisticsSnapshot(long count, List<String> symbols, double[] means, double[] m2) {
        if (count <= 0) throw new IllegalArgumentException("Empty statistics");
        this.count = count;
        this.symbols = List.copyOf(symbols);
        this.means = means.clone();
        this.m2 = m2.clone();
        if (symbols.isEmpty() || means.length != symbols.size() || m2.length != means.length) {
            throw new IllegalArgumentException("Statistics dimensions differ");
        }
        for (int i = 0; i < means.length; i++) {
            Checks.finite(this.means[i], "mean");
            Checks.finite(this.m2[i], "M2");
            if (this.m2[i] < 0) throw new IllegalArgumentException("Negative M2");
        }
    }

    public long getCount() { return count; }
    public List<String> getSymbols() { return symbols; }
    public double getMean(int asset) { return means[asset]; }

    public double getVariance(int asset) {
        if (count < 2) throw new IllegalStateException("Variance needs two samples");
        return m2[asset] / (count - 1);
    }

    public double getStandardError(int asset) {
        return Math.sqrt(getVariance(asset) / count);
    }
}