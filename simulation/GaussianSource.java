package simulation;

/** A stream of pseudo-random standard Gaussian values, owned by one scenario. */
public interface GaussianSource {
    double nextGaussian();
}
