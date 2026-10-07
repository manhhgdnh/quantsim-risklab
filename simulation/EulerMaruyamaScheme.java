package simulation;

import util.Checks;

/** Euler-Maruyama without positivity clipping, so convergence tests use the actual scheme. */
public final class EulerMaruyamaScheme<M extends StochasticModel>
        implements DiscretizationScheme<M> {
    @Override
    public void step(M model, double time, double[] state, double dt,
                     double[] deltaW, double[] next) {
        DiscretizationScheme.validateStep(model, time, state, dt, deltaW, next);
        for (int i = 0; i < state.length; i++) {
            next[i] = Checks.result(state[i] + model.drift(i, time, state) * dt
                    + model.diffusionDiagonal(i, time, state) * deltaW[i], "Euler step");
        }
    }
}
