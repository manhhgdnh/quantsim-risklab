package simulation;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.Callable;
import model.MarketState;
import model.SamplePath;
import model.SimulationParameters;
import model.SimulationScenario;
import util.Checks;

final class SimulationWorker implements Callable<ChunkResult> {
    private final int chunkId, first, limit;
    private final GBMModel model;
    private final PathSimulator<GBMModel> simulator;
    private final double endTime;

    SimulationWorker(int chunkId, int first, int limit, GBMModel model,
                     DiscretizationScheme<GBMModel> scheme, CorrelationEngine correlation,
                     MarketState initial, SimulationParameters parameters) {
        this.chunkId = chunkId;
        this.first = first;
        this.limit = limit;
        this.model = model;
        simulator = new PathSimulator<>(model, scheme, correlation, initial, parameters);
        endTime = initial.getTime() + parameters.getHorizon();
    }

    @Override
    public ChunkResult call() {
        List<SimulationScenario> scenarios = new ArrayList<>(limit - first);
        List<SamplePath> paths = new ArrayList<>();
        SimulationStatistics statistics = new SimulationStatistics(model.dimension());
        for (int id = first; id < limit; id++) {
            Checks.checkCancelled();
            PathSimulator.PathResult result = simulator.simulate(id);
            statistics.add(result.terminal());
            Map<String, Double> prices = new TreeMap<>();
            for (int i = 0; i < model.dimension(); i++) {
                prices.put(model.getSymbols().get(i), result.terminal()[i]);
            }
            scenarios.add(new SimulationScenario(id, new MarketState(endTime, prices)));
            if (result.path() != null) paths.add(result.path());
        }
        return new ChunkResult(chunkId, scenarios, paths, statistics);
    }
}
