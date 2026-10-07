package finance;

import java.util.Objects;
import model.MarketState;
import util.Checks;

/** Values a fixed portfolio at one market state. */
public final class PortfolioPricer {
    public double value(Portfolio portfolio, MarketState state) {
        Objects.requireNonNull(portfolio, "portfolio");
        Objects.requireNonNull(state, "marketState");
        double total = 0;
        for (Position position : portfolio.getPositions()) {
            total = Checks.result(total + position.value(state), "portfolio value");
        }
        return total;
    }
}