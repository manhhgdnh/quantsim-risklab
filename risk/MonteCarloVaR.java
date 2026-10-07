package risk;

import java.util.Objects;

/** Empirical quantile: sortedLosses[ceil(alpha * M) - 1]. */
public final class MonteCarloVaR implements RiskMeasure {
    @Override
    public double compute(double[] losses, double alpha) {
        EmpiricalLossDistribution.validateConfidence(alpha);
        return computeSorted(new EmpiricalLossDistribution(losses), alpha);
    }

    @Override
    public double computeSorted(EmpiricalLossDistribution losses, double alpha) {
        Objects.requireNonNull(losses, "losses");
        EmpiricalLossDistribution.validateConfidence(alpha);
        int index = (int) Math.ceil(alpha * losses.size()) - 1;
        return losses.get(index);
    }
}