package simulation;

import java.util.SplittableRandom;

/** Box-Muller transform with one cached value. This object is not shared by workers. */
public final class BoxMullerGaussianSource implements GaussianSource {
    private final SplittableRandom random;
    private boolean hasSpare;
    private double spare;

    public BoxMullerGaussianSource(long seed) { random = new SplittableRandom(seed); }

    @Override
    public double nextGaussian() {
        if (hasSpare) {
            hasSpare = false;
            return spare;
        }
        double u1 = 1.0 - random.nextDouble(); // (0, 1], so log(0) cannot occur.
        double u2 = random.nextDouble();
        double radius = Math.sqrt(-2.0 * Math.log(u1));
        double angle = 2.0 * Math.PI * u2;
        spare = radius * Math.sin(angle);
        hasSpare = true;
        return radius * Math.cos(angle);
    }
}
