package finance;

import java.util.List;
import java.util.Objects;
import model.MarketState;
import model.SimulationScenario;
import util.Checks;

/** PnL = terminal value - initial value, with unchanged positions. */
public final class PnLCalculator {
    private final PortfolioPricer pricer;

    public PnLCalculator(PortfolioPricer pricer) {
        this.pricer = Objects.requireNonNull(pricer, "portfolioPricer");
    }

    public double calculate(Portfolio portfolio, MarketState initial,
                            SimulationScenario scenario) {
        Objects.requireNonNull(scenario, "scenario");
        double initialValue = pricer.value(portfolio, initial);
        return Checks.result(pricer.value(portfolio, scenario.getTerminalState())
                - initialValue, "PnL for scenario " + scenario.getScenarioId());
    }

    public double[] calculateDistribution(Portfolio portfolio, MarketState initial,
                                           List<SimulationScenario> scenarios) {
        return calculateDistribution(portfolio, pricer.value(portfolio, initial), scenarios);
    }

    /** Reuses an initial value already computed by RiskEngine. */
    public double[] calculateDistribution(Portfolio portfolio, double initialValue,
                                           List<SimulationScenario> scenarios) {
        Objects.requireNonNull(portfolio, "portfolio");
        Objects.requireNonNull(scenarios, "scenarios");
        Checks.finite(initialValue, "initialValue");
        if (scenarios.isEmpty()) throw new IllegalArgumentException("Empty scenarios");
        double[] pnl = new double[scenarios.size()];
        int i = 0;
        for (SimulationScenario scenario : scenarios) {
            Checks.checkCancelled();
            Objects.requireNonNull(scenario, "scenario");
            pnl[i++] = Checks.result(
                    pricer.value(portfolio, scenario.getTerminalState()) - initialValue,
                    "PnL for scenario " + scenario.getScenarioId());
        }
        return pnl;
    }
}