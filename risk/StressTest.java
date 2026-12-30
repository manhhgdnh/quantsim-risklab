package risk;

import finance.Portfolio;
import finance.PortfolioPricer;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import model.MarketState;
import util.Checks;

/** Instantaneous relative shocks: stressed price = price * (1 + shock). */
public final class StressTest {
    private final PortfolioPricer pricer;

    public StressTest(PortfolioPricer pricer) {
        this.pricer = Objects.requireNonNull(pricer, "portfolioPricer");
    }

    public MarketState applyShocks(MarketState base, Map<String, Double> relativeShocks) {
        Objects.requireNonNull(base, "baseState");
        Objects.requireNonNull(relativeShocks, "relativeShocks");

        Map<String, Double> shocks = new TreeMap<>();
        for (var entry : relativeShocks.entrySet()) {
            String symbol = Checks.symbol(entry.getKey());
            double shock = Checks.finite(Objects.requireNonNull(entry.getValue()), "shock");

            if (shock < -1) {
                throw new IllegalArgumentException("Shock below -100%: " + symbol);
            }

            if (!base.containsSymbol(symbol)) {
                throw new IllegalArgumentException("Unknown symbol: " + symbol);
            }

            if (shocks.putIfAbsent(symbol, shock) != null) {
                throw new IllegalArgumentException("Duplicate normalized shock: " + symbol);
            }
        }

        Map<String, Double> prices = new TreeMap<>();
        for (String symbol : base.getSymbols()) {
            prices.put(symbol, Checks.result(
                    base.getPrice(symbol) * (1 + shocks.getOrDefault(symbol, 0.0)),
                    "stress price " + symbol));
        }

        return new MarketState(base.getTime(), prices);
    }

    public double computeStressedValue(Portfolio portfolio, MarketState base,
                                       Map<String, Double> shocks) {
        return pricer.value(portfolio, applyShocks(base, shocks));
    }

    public double computePnL(Portfolio portfolio, MarketState base,
                            Map<String, Double> shocks) {
        double initialValue = pricer.value(portfolio, base);
        return Checks.result(computeStressedValue(portfolio, base, shocks) - initialValue, "stress PnL");
    }
}