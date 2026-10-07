package model;

import java.util.Map;
import java.util.Objects;
import java.util.Set;
import util.Checks;

/** Immutable market snapshot. Time is measured in years. */
public final class MarketState {
    private final double time;
    private final Map<String, Double> prices;

    public MarketState(double time, Map<String, Double> prices) {
        this.time = Checks.finite(time, "time");
        if (time < 0) throw new IllegalArgumentException("Negative time");
        this.prices = Checks.assetMap(prices, "prices", true);
    }

    public double getTime() {
        return time;
    }

    public Map<String, Double> getPrices() {
        return prices;
    }

    public Set<String> getSymbols() {
        return prices.keySet();
    }

    public double getPrice(String symbol) {
        String key = Checks.symbol(symbol);
        Double price = prices.get(key);
        if (price == null) throw new IllegalArgumentException("Unknown symbol: " + key);
        return price;
    }

    public boolean containsSymbol(String symbol) {
        return prices.containsKey(Checks.symbol(symbol));
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof MarketState s
                && Double.compare(time, s.time) == 0 && prices.equals(s.prices);
    }

    @Override public int hashCode() { return Objects.hash(time, prices); }
    @Override public String toString() { return "MarketState{" + time + ", " + prices + "}"; }
}