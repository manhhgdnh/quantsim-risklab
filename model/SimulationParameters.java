package model;

import java.util.List;
import java.util.Map;
import java.util.Set;
import util.Checks;

/** Immutable run configuration. Asset maps use a common alphabetical order. */
public final class SimulationParameters {
    private final double horizon;
    private final int steps, paths, threads, samplePaths, chunkSize;
    private final long seed;
    private final Map<String, Double> drifts, volatilities;
    private final List<AssetParameters> assets;

    public SimulationParameters(double horizon, int steps, int paths, long seed,
                                int threads, Map<String, Double> drifts,
                                Map<String, Double> volatilities) {
        this(horizon, steps, paths, seed, threads, drifts, volatilities, 0, 256);
    }

    public SimulationParameters(double horizon, int steps, int paths, long seed,
                                int threads, Map<String, Double> drifts,
                                Map<String, Double> volatilities,
                                int samplePaths, int chunkSize) {
        Checks.finite(horizon, "horizon");
        if (horizon <= 0 || steps <= 0 || paths <= 0 || threads <= 0) {
            throw new IllegalArgumentException("Horizon, steps, paths and threads must be positive");
        }
        if (samplePaths < 0 || samplePaths > paths || chunkSize <= 0) {
            throw new IllegalArgumentException("Require 0 <= samplePaths <= paths and chunkSize > 0");
        }
        if (samplePaths > 0 && steps == Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Too many steps to store N + 1 points");
        }
        if (horizon / steps == 0) throw new IllegalArgumentException("Time step underflow");
        this.horizon = horizon;
        this.steps = steps;
        this.paths = paths;
        this.seed = seed;
        this.threads = threads;
        this.samplePaths = samplePaths;
        this.chunkSize = chunkSize;
        this.drifts = Checks.assetMap(drifts, "drifts", false);
        this.volatilities = Checks.assetMap(volatilities, "volatilities", true);
        if (!this.drifts.keySet().equals(this.volatilities.keySet())) {
            throw new IllegalArgumentException("Drift/volatility symbols differ");
        }
        this.assets = this.drifts.keySet().stream()
                .map(s -> new AssetParameters(s, this.drifts.get(s), this.volatilities.get(s)))
                .toList();
    }

    public double getHorizon() {
        return horizon;
    }

    public double getTimeStep() {
        return horizon / steps;
    }

    public int getNumberOfSteps() {
        return steps;
    }

    public int getNumberOfPaths() {
        return paths;
    }

    public long getSeed() {
        return seed;
    }

    public int getNumberOfThreads() {
        return threads;
    }

    public int getSamplePathCount() {
        return samplePaths;
    }

    public int getChunkSize() {
        return chunkSize;
    }

    public Map<String, Double> getDrifts() {
        return drifts;
    }

    public Map<String, Double> getVolatilities() {
        return volatilities;
    }

    public Set<String> getSymbols() {
        return drifts.keySet();
    }

    public List<AssetParameters> getAssets() {
        return assets;
    }

    public double getDrift(String symbol) {
        return lookup(drifts, symbol);
    }

    public double getVolatility(String symbol) {
        return lookup(volatilities, symbol);
    }

    private static double lookup(Map<String, Double> map, String symbol) {
        String key = Checks.symbol(symbol);
        Double value = map.get(key);
        if (value == null) throw new IllegalArgumentException("Unknown symbol: " + key);
        return value;
    }

    @Override
    public String toString() {
        return "H=" + horizon + ", N=" + steps + ", M=" + paths + ", seed=" + seed
                + ", threads=" + threads + ", K=" + samplePaths + ", chunk=" + chunkSize
                + ", drift=" + drifts + ", volatility=" + volatilities;
    }
}