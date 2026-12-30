package simulation;

import java.util.List;
import model.MarketState;
import model.SamplePath;
import model.SimulationParameters;
import util.Checks;

/** Reusable workspace owned by one worker. No arrays are shared between workers. */
final class PathSimulator<M extends StochasticModel> {
    private final M model;
    private final DiscretizationScheme<M> scheme;
    private final CorrelationEngine correlation;
    private final SimulationParameters parameters;
    private final RandomStreamFactory streams = new RandomStreamFactory();
    private final double start, end, dt, rootDt;
    private final double[] initial, z, deltaW;
    private double[] state, next;

    PathSimulator(M model, DiscretizationScheme<M> scheme, CorrelationEngine correlation,
                  MarketState initialState, SimulationParameters parameters) {
        this.model = model;
        this.scheme = scheme;
        this.correlation = correlation;
        this.parameters = parameters;
        List<String> symbols = model.getSymbols();
        if (!symbols.equals(correlation.getSymbols())
                || !initialState.getSymbols().equals(parameters.getSymbols())) {
            throw new IllegalArgumentException("Asset orders or initial symbols differ");
        }
        start = initialState.getTime();
        dt = parameters.getTimeStep();
        rootDt = Math.sqrt(dt);
        end = Checks.result(start + parameters.getHorizon(), "terminal time");
        if (end <= start || start + dt <= start || end - dt >= end) {
            throw new IllegalArgumentException("Time grid is not representable");
        }
        int d = model.dimension();
        initial = new double[d];
        for (int i = 0; i < d; i++) {
            initial[i] = initialState.getPrice(symbols.get(i));
            if (initial[i] <= 0) throw new IllegalArgumentException("GBM needs positive initial prices");
        }
        state = new double[d];
        next = new double[d];
        z = new double[d];
        deltaW = new double[d];
    }

    PathResult simulate(long id) {
        System.arraycopy(initial, 0, state, 0, state.length);
        GaussianSource random = streams.create(parameters.getSeed(), id);
        int n = parameters.getNumberOfSteps();
        boolean retain = id < parameters.getSamplePathCount();
        double[] times = retain ? new double[n + 1] : null;
        double[][] values = retain ? new double[n + 1][state.length] : null;
        if (retain) {
            times[0] = start;
            System.arraycopy(state, 0, values[0], 0, state.length);
        }
        for (int step = 0; step < n; step++) {
            if ((step & 63) == 0) Checks.checkCancelled();
            for (int i = 0; i < z.length; i++) z[i] = random.nextGaussian();
            correlation.transform(z, deltaW);
            for (int i = 0; i < deltaW.length; i++) deltaW[i] *= rootDt;
            scheme.step(model, start + step * dt, state, dt, deltaW, next);
            for (int i = 0; i < next.length; i++) {
                if (!Double.isFinite(next[i]) || next[i] <= 0) {
                    throw new ArithmeticException("Invalid price: scenario=" + id
                            + ", step=" + (step + 1) + ", asset=" + model.getSymbols().get(i)
                            + ". Check the model parameters and time step.");
                }
            }
            double[] swap = state;
            state = next;
            next = swap;
            if (retain) {
                times[step + 1] = step == n - 1 ? end : start + (step + 1) * dt;
                System.arraycopy(state, 0, values[step + 1], 0, state.length);
            }
        }
        SamplePath path = retain ? new SamplePath(id, model.getSymbols(), times, values) : null;
        return new PathResult(state.clone(), path);
    }

    record PathResult(double[] terminal, SamplePath path) {}
}
