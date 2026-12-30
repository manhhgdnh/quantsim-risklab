package simulation;

import util.Checks;

/** Exact GBM transition on the chosen time grid. */
public final class ExactGBMScheme implements DiscretizationScheme<GBMModel> {
    @Override
    public void step(GBMModel model, double time, double[] state, double dt,
                     double[] deltaW, double[] next) {
        DiscretizationScheme.validateStep(model, time, state, dt, deltaW, next);
        for (int i = 0; i < state.length; i++) {
            double sigma = model.getVolatility(i);
            double exponent = (model.getDrift(i) - 0.5 * sigma * sigma) * dt
                    + sigma * deltaW[i];
            next[i] = Checks.result(state[i] * Math.exp(exponent), "exact GBM step");
        }
    }
}
