package risk;

import finance.PnLCalculator;
import finance.Portfolio;
import finance.PortfolioPricer;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import model.MarketState;
import model.SimulationResult;
import model.SimulationScenario;
import util.Checks;

/** Coordinates risk analysis for one fixed future horizon. */
public final class RiskEngine {
    private final PortfolioPricer pricer;
    private final PnLCalculator pnlCalculator;
    private final RiskMeasure valueAtRisk, expectedShortfall;

    public RiskEngine(PortfolioPricer pricer, PnLCalculator pnlCalculator,
                      RiskMeasure valueAtRisk, RiskMeasure expectedShortfall) {
        this.pricer = Objects.requireNonNull(pricer, "portfolioPricer");
        this.pnlCalculator = Objects.requireNonNull(pnlCalculator, "pnlCalculator");
        this.valueAtRisk = Objects.requireNonNull(valueAtRisk, "valueAtRisk");
        this.expectedShortfall = Objects.requireNonNull(expectedShortfall, "expectedShortfall");
    }

    public SimulationResult analyze(Portfolio portfolio, MarketState initial,
                                    List<SimulationScenario> scenarios, double[] confidenceLevels) {
        Objects.requireNonNull(portfolio, "portfolio");
        Objects.requireNonNull(initial, "initialState");
        double[] levels = validateLevels(confidenceLevels);
        List<SimulationScenario> batch = List.copyOf(Objects.requireNonNull(scenarios));
        if (batch.isEmpty()) throw new IllegalArgumentException("Empty scenarios");
        double endTime = batch.get(0).getTerminalState().getTime();
        if (endTime <= initial.getTime()) throw new IllegalArgumentException("Horizon must be future");
        Set<Long> ids = new HashSet<>();
        for (SimulationScenario scenario : batch) {
            Checks.checkCancelled();
            if (Double.compare(scenario.getTerminalState().getTime(), endTime) != 0) {
                throw new IllegalArgumentException("Scenarios have different terminal times");
            }
            if (!ids.add(scenario.getScenarioId())) {
                throw new IllegalArgumentException("Duplicate scenario ID: " + scenario.getScenarioId());
            }
        }

        double initialValue = pricer.value(portfolio, initial);
        double[] pnl = pnlCalculator.calculateDistribution(portfolio, initialValue, batch);
        double[] losses = new double[pnl.length];
        for (int i = 0; i < pnl.length; i++) losses[i] = -pnl[i];
        EmpiricalLossDistribution distribution = new EmpiricalLossDistribution(losses);
        Map<Double, Double> var = new TreeMap<>(), es = new TreeMap<>();
        for (double alpha : levels) {
            Checks.checkCancelled();
            var.put(alpha, Checks.result(valueAtRisk.computeSorted(distribution, alpha), "VaR"));
            es.put(alpha, Checks.result(expectedShortfall.computeSorted(distribution, alpha), "ES"));
        }
        return new SimulationResult(initialValue, pnl, var, es);
    }

    public static double[] validateLevels(double[] levels) {
        double[] copy = Objects.requireNonNull(levels, "confidenceLevels").clone();
        if (copy.length == 0) throw new IllegalArgumentException("Empty confidence levels");
        Set<Double> unique = new HashSet<>();
        for (double alpha : copy) {
            EmpiricalLossDistribution.validateConfidence(alpha);
            if (!unique.add(alpha)) throw new IllegalArgumentException("Duplicate confidence level");
        }
        return copy;
    }
}