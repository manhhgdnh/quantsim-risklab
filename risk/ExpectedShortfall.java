package risk;

import java.util.Objects;
import util.Checks;

/** Average of the worst (1 - alpha) mass, including a fractional boundary. */
public final class ExpectedShortfall implements RiskMeasure {
    @Override
    public double compute(double[] losses, double alpha) {
        EmpiricalLossDistribution.validateConfidence(alpha);
        return computeSorted(new EmpiricalLossDistribution(losses), alpha);
    }

    @Override
    public double computeSorted(EmpiricalLossDistribution losses, double alpha) {
        Objects.requireNonNull(losses, "losses");
        EmpiricalLossDistribution.validateConfidence(alpha);
        int n = losses.size();
        double mass = n * (1.0 - alpha);
        if (mass <= 1.0) return losses.get(n - 1);

        int whole = (int) Math.floor(mass);
        double fraction = mass - whole;
        int first = n - whole;
        double low = losses.get(fraction > 0 ? first - 1 : first);
        double high = losses.get(n - 1);
        double scale = Math.max(Math.abs(low), Math.abs(high));
        if (scale == 0) return 0;

        // Scaling prevents overflow; compensated summation reduces round-off.
        double sum = 0, correction = 0;
        if (fraction > 0) sum = fraction * (losses.get(first - 1) / scale);
        for (int i = first; i < n; i++) {
            if ((i & 4095) == 0) Checks.checkCancelled();
            double y = losses.get(i) / scale - correction;
            double next = sum + y;
            correction = (next - sum) - y;
            sum = next;
        }

        // A weighted mean lies in [low, high]; enforce this against round-off.
        double scaledMean = Math.max(low / scale, Math.min(high / scale, sum / mass));
        return Checks.result(scale * scaledMean, "Expected Shortfall");
    }
}