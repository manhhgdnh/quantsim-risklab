package risk;

/** Measures use signed losses and must leave input data unchanged. */
public interface RiskMeasure {
    double compute(double[] lossDistribution, double confidenceLevel);

    /** Existing implementations remain compatible with the array-based API. */
    default double computeSorted(EmpiricalLossDistribution losses, double alpha) {
        return compute(losses.toArray(), alpha);
    }
}
