package risk;

import java.util.Arrays;
import java.util.Objects;
import util.Checks;

/** A defensive, sorted copy reused by VaR and ES. */
public final class EmpiricalLossDistribution {
    private final double[] losses;

    public EmpiricalLossDistribution(double[] input) {
        losses = Objects.requireNonNull(input, "lossDistribution").clone();
        if (losses.length == 0) throw new IllegalArgumentException("Empty losses");
        for (double loss : losses) Checks.finite(loss, "loss");
        Checks.checkCancelled();
        Arrays.sort(losses);
        Checks.checkCancelled();
    }

    public int size() { return losses.length; }
    public double get(int index) { return losses[index]; }
    public double[] toArray() { return losses.clone(); }

    public static void validateConfidence(double alpha) {
        if (!Double.isFinite(alpha) || alpha <= 0 || alpha >= 1) {
            throw new IllegalArgumentException("Require finite 0 < alpha < 1");
        }
    }
}