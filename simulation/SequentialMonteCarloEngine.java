package simulation;

import java.util.function.IntConsumer;
import model.MarketState;
import model.MonteCarloResult;
import model.SimulationParameters;

public final class SequentialMonteCarloEngine implements MonteCarloEngine {
    private final MonteCarloRunner runner;

    public SequentialMonteCarloEngine(DiscretizationScheme<GBMModel> scheme,
                                      CorrelationEngine correlation) {
        runner = new MonteCarloRunner(scheme, correlation);
    }

    @Override
    public MonteCarloResult simulate(MarketState initial, SimulationParameters parameters,
                                     IntConsumer progress) {
        return runner.run(initial, parameters, false, progress);
    }
}
