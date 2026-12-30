package simulation;

import java.util.function.IntConsumer;
import model.MarketState;
import model.MonteCarloResult;
import model.SimulationParameters;

/** Progress callbacks run on the calling/coordinating thread; UI updates must be marshalled to the EDT. */
public interface MonteCarloEngine {
    MonteCarloResult simulate(MarketState initial, SimulationParameters parameters,
                              IntConsumer progress);

    default MonteCarloResult simulate(MarketState initial, SimulationParameters parameters) {
        return simulate(initial, parameters, ignored -> {});
    }
}
