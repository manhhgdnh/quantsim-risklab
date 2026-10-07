package finance;

import java.util.Objects;
import model.MarketState;
import util.Checks;

/** A stock keeps its identity; market prices belong to MarketState. */
public final class Stock implements FinancialInstrument {
    private final String symbol;

    public Stock(String symbol) {
        this.symbol = Checks.symbol(symbol);
    }

    @Override public String getSymbol() {
        return symbol;
    }

    @Override
    public double value(MarketState marketState) {
        return Objects.requireNonNull(marketState, "marketState").getPrice(symbol);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Stock stock && symbol.equals(stock.symbol);
    }

    @Override public int hashCode() {
        return symbol.hashCode();
    }

    @Override public String toString() {
        return "Stock{" + symbol + "}";
    }
}