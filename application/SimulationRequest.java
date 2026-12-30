package application;

import finance.Portfolio;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import model.MarketState;
import model.SimulationParameters;
import risk.RiskEngine;
import util.Checks;

/** Immutable application input. A correlation matrix always travels with its asset order. */
public final class SimulationRequest {
    public enum Scheme { EXACT, EULER_MARUYAMA }
    public enum Execution { SEQUENTIAL, PARALLEL }

    private final Portfolio portfolio;
    private final MarketState initial;
    private final SimulationParameters parameters;
    private final double[][] correlation;
    private final double[] levels;
    private final Scheme scheme;
    private final Execution execution;

    public SimulationRequest(Portfolio portfolio, MarketState initial, SimulationParameters parameters,
                             List<String> matrixSymbols, double[][] matrix, double[] levels,
                             Scheme scheme, Execution execution) {
        this.portfolio = Objects.requireNonNull(portfolio);
        this.initial = Objects.requireNonNull(initial);
        this.parameters = Objects.requireNonNull(parameters);
        this.scheme = Objects.requireNonNull(scheme);
        this.execution = Objects.requireNonNull(execution);
        this.levels = RiskEngine.validateLevels(levels);
        List<String> order = List.copyOf(matrixSymbols).stream().map(Checks::symbol).toList();
        List<String> canonical = List.copyOf(parameters.getSymbols());
        if (new HashSet<>(order).size() != order.size()
                || !new HashSet<>(order).equals(parameters.getSymbols())
                || !initial.getSymbols().equals(parameters.getSymbols())) {
            throw new IllegalArgumentException("Initial/model/matrix symbols differ");
        }
        Objects.requireNonNull(matrix);
        int d = order.size();
        if (matrix.length != d) throw new IllegalArgumentException("Wrong matrix dimension");
        for (double[] row : matrix) {
            if (row == null || row.length != d) throw new IllegalArgumentException("Matrix is not square");
        }
        correlation = new double[d][d];
        // Reorder both axes; sorting only the asset list would change the model.
        for (int i = 0; i < d; i++) {
            for (int j = 0; j < d; j++) {
                correlation[i][j] = Checks.finite(
                        matrix[order.indexOf(canonical.get(i))][order.indexOf(canonical.get(j))],
                        "correlation");
            }
        }
    }

    public Portfolio getPortfolio() { return portfolio; }
    public MarketState getInitialState() { return initial; }
    public SimulationParameters getParameters() { return parameters; }
    public Scheme getScheme() { return scheme; }
    public Execution getExecution() { return execution; }
    public double[] getConfidenceLevels() { return levels.clone(); }

    public double[][] getCorrelation() {
        double[][] copy = new double[correlation.length][];
        for (int i = 0; i < copy.length; i++) copy[i] = correlation[i].clone();
        return copy;
    }
}
