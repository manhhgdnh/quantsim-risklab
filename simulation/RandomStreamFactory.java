package simulation;

/** Scenario-based seeds make scheduling independent of random-number assignment. */
public final class RandomStreamFactory {
    public GaussianSource create(long masterSeed, long scenarioId) {
        if (scenarioId < 0) throw new IllegalArgumentException("Negative scenario ID");
        return new BoxMullerGaussianSource(mix64(masterSeed + 0x9E3779B97F4A7C15L * scenarioId));
    }

    // SplitMix64 finalizer; long overflow is intentional in this integer mixing.
    private static long mix64(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
