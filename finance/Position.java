package finance;

import java.util.Objects;
import model.MarketState;
import util.Checks;

/** Positive quantity means long; negative quantity means short. */
public final class Position {
    private final FinancialInstrument instrument;
    private final double quantity;

    public Position(FinancialInstrument instrument, double quantity) {
        this.instrument = Objects.requireNonNull(instrument, "instrument");
        this.quantity = Checks.finite(quantity, "quantity");

        if (quantity == 0) {
            throw new IllegalArgumentException("Zero quantity");
        }
    }

    public FinancialInstrument getInstrument() {
        return instrument;
    }

    public double getQuantity() {
        return quantity;
    }

    public boolean isLong() {
        return quantity > 0;
    }

    public boolean isShort() {
        return quantity < 0;
    }

    public double value(MarketState state) {
        Objects.requireNonNull(state, "marketState");
        return Checks.result(quantity * instrument.value(state),
                "position " + instrument.getSymbol());
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Position p
                && Double.compare(quantity, p.quantity) == 0
                && instrument.equals(p.instrument);
    }

    @Override public int hashCode() {
        return Objects.hash(instrument, quantity);
    }

    @Override public String toString() {
        return instrument + " x " + quantity;
    }
}