package simulation;

import java.util.List;

/** Price model with diagonal diffusion and externally correlated Brownian increments. */
public interface StochasticModel {
    int dimension();
    List<String> getSymbols();
    double drift(int asset, double time, double[] state);
    double diffusionDiagonal(int asset, double time, double[] state);
}
