package simulation;

import java.util.List;
import model.StatisticsSnapshot;
import util.Checks;

/** Worker-local Welford accumulator for endpoint means and sample variances. */
public final class SimulationStatistics {
    private long count;
    private final double[] mean, m2;

    public SimulationStatistics(int dimension) {
        if (dimension <= 0) throw new IllegalArgumentException("Invalid dimension");
        mean = new double[dimension];
        m2 = new double[dimension];
    }

    public void add(double[] values) {
        if (values.length != mean.length) throw new IllegalArgumentException("Wrong dimension");
        long nextCount = Math.addExact(count, 1);
        for (int i = 0; i < mean.length; i++) {
            double x = Checks.finite(values[i], "observation");
            double delta = x - mean[i];
            double nextMean = Checks.result(mean[i] + delta / nextCount, "Welford mean");
            m2[i] = Checks.result(m2[i] + delta * (x - nextMean), "Welford M2");
            mean[i] = nextMean;
        }
        count = nextCount;
    }

    /** Merge order is fixed by chunk ID in both execution modes. */
    public void merge(SimulationStatistics other) {
        if (other.mean.length != mean.length) throw new IllegalArgumentException("Wrong dimension");
        if (other.count == 0) return;
        if (count == 0) {
            count = other.count;
            System.arraycopy(other.mean, 0, mean, 0, mean.length);
            System.arraycopy(other.m2, 0, m2, 0, m2.length);
            return;
        }
        long total = Math.addExact(count, other.count);
        double weight = (double) other.count / total;
        for (int i = 0; i < mean.length; i++) {
            double delta = other.mean[i] - mean[i];
            m2[i] = Checks.result(m2[i] + other.m2[i]
                    + delta * delta * ((double) count * other.count / total), "merged M2");
            mean[i] = Checks.result(mean[i] + delta * weight, "merged mean");
        }
        count = total;
    }

    public StatisticsSnapshot snapshot(List<String> symbols) {
        return new StatisticsSnapshot(count, symbols, mean, m2);
    }
}
