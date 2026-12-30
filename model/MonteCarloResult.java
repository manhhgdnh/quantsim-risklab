package model;

import java.util.List;
import java.util.Objects;
import util.Checks;

/** Raw simulation output, separate from portfolio risk results. */
public final class MonteCarloResult {
    private final List<SimulationScenario> scenarios;
    private final List<SamplePath> samplePaths;
    private final StatisticsSnapshot statistics;
    private final SimulationParameters parameters;
    private final MarketState initialState;
    private final double[][] correlation;
    private final String scheme;
    private final long elapsedNanos;

    public MonteCarloResult(List<SimulationScenario> scenarios, List<SamplePath> samplePaths,
                            StatisticsSnapshot statistics, SimulationParameters parameters,
                            MarketState initialState,
                            double[][] correlation, String scheme, long elapsedNanos) {
        this.scenarios = List.copyOf(scenarios);
        this.samplePaths = List.copyOf(samplePaths);
        this.statistics = Objects.requireNonNull(statistics);
        this.parameters = Objects.requireNonNull(parameters);
        this.initialState = Objects.requireNonNull(initialState);
        this.correlation = copy(correlation);
        this.scheme = Objects.requireNonNull(scheme);
        this.elapsedNanos = elapsedNanos;
        if (scenarios.size() != parameters.getNumberOfPaths()
                || statistics.getCount() != scenarios.size()
                || samplePaths.size() != parameters.getSamplePathCount()) {
            throw new IllegalArgumentException("Incomplete simulation result");
        }
        List<String> symbols = List.copyOf(parameters.getSymbols());
        if (elapsedNanos < 0 || !symbols.equals(statistics.getSymbols())
                || this.correlation.length != symbols.size()) {
            throw new IllegalArgumentException("Invalid simulation metadata");
        }
        for (double[] row : this.correlation) {
            if (row.length != symbols.size()) throw new IllegalArgumentException("Invalid matrix");
            for (double value : row) Checks.finite(value, "correlation");
        }
        double end = Checks.result(initialState.getTime() + parameters.getHorizon(), "terminal time");
        for (int i = 0; i < this.scenarios.size(); i++) {
            SimulationScenario scenario = this.scenarios.get(i);
            if (scenario.getScenarioId() != i || scenario.getTerminalState().getTime() != end
                    || !scenario.getTerminalState().getSymbols().equals(parameters.getSymbols())) {
                throw new IllegalArgumentException("Invalid scenario ordering, time or symbols");
            }
        }
    }

    private static double[][] copy(double[][] source) {
        double[][] result = new double[source.length][];
        for (int i = 0; i < source.length; i++) result[i] = source[i].clone();
        return result;
    }

    public List<SimulationScenario> getScenarios() { return scenarios; }
    public List<SamplePath> getSamplePaths() { return samplePaths; }
    public StatisticsSnapshot getStatistics() { return statistics; }
    public SimulationParameters getParameters() { return parameters; }
    public MarketState getInitialState() { return initialState; }
    public double[][] getCorrelation() { return copy(correlation); }
    public String getScheme() { return scheme; }
    public long getElapsedNanos() { return elapsedNanos; }
}