package model;

import java.util.List;
import java.util.Objects;
import util.Checks;

/** Selected numerical path. Arrays are copied on input and output. */
public final class SamplePath {
    private final long scenarioId;
    private final List<String> symbols;
    private final double[] times;
    private final double[][] values;

    public SamplePath(long scenarioId, List<String> symbols, double[] times, double[][] values) {
        if (scenarioId < 0) throw new IllegalArgumentException("Negative scenario ID");
        this.scenarioId = scenarioId;
        this.symbols = List.copyOf(symbols);
        this.times = Objects.requireNonNull(times, "times").clone();
        Objects.requireNonNull(values, "values");
        if (this.symbols.isEmpty() || times.length < 2 || values.length != times.length) {
            throw new IllegalArgumentException("Invalid path dimensions");
        }
        this.values = new double[values.length][];
        for (int k = 0; k < values.length; k++) {
            Checks.finite(this.times[k], "time");
            if (this.times[k] < 0 || (k > 0 && this.times[k] <= this.times[k - 1])) {
                throw new IllegalArgumentException("Path times must increase");
            }
            this.values[k] = Objects.requireNonNull(values[k], "path row").clone();
            if (this.values[k].length != symbols.size()) throw new IllegalArgumentException("Invalid row size");
            for (double value : this.values[k]) Checks.finite(value, "path value");
        }
    }

    public long getScenarioId() { return scenarioId; }
    public List<String> getSymbols() { return symbols; }
    public int size() { return times.length; }
    public double getTime(int step) { return times[step]; }
    public double getValue(int step, int asset) { return values[step][asset]; }
    public double[] getTimes() { return times.clone(); }
    public double[][] getValues() {
        double[][] copy = new double[values.length][];
        for (int i = 0; i < values.length; i++) copy[i] = values[i].clone();
        return copy;
    }
}