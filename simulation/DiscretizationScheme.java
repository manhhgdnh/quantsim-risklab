package simulation;

import java.util.Objects;
import util.Checks;

/** One step using DeltaW already scaled by sqrt(dt). The input state is unchanged. */
public interface DiscretizationScheme<M extends StochasticModel> {
    void step(M model, double time, double[] state, double dt,
              double[] deltaW, double[] nextState);

    static void validateStep(StochasticModel model, double time, double[] state,
                             double dt, double[] deltaW, double[] next) {
        Objects.requireNonNull(model);
        Objects.requireNonNull(state);
        Objects.requireNonNull(deltaW);
        Objects.requireNonNull(next);
        Checks.finite(time, "time");
        Checks.finite(dt, "dt");
        int d = model.dimension();
        if (dt <= 0 || state.length != d || deltaW.length != d || next.length != d
                || next == state || next == deltaW) {
            throw new IllegalArgumentException("Invalid step arguments or aliased output");
        }
        for (int i = 0; i < d; i++) {
            Checks.finite(state[i], "state");
            Checks.finite(deltaW[i], "DeltaW");
        }
    }
}
