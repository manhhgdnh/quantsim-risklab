package application;

import finance.PnLCalculator;
import finance.PortfolioPricer;
import java.util.List;
import java.util.Objects;
import java.util.function.IntConsumer;
import model.MonteCarloResult;
import model.SimulationResult;
import risk.ExpectedShortfall;
import risk.MonteCarloVaR;
import risk.RiskEngine;
import simulation.CorrelationEngine;
import simulation.DiscretizationScheme;
import simulation.EulerMaruyamaScheme;
import simulation.ExactGBMScheme;
import simulation.GBMModel;
import simulation.MonteCarloEngine;
import simulation.ParallelMonteCarloEngine;
import simulation.SequentialMonteCarloEngine;
import util.Checks;

/** Application entry point shared by CLI and Swing; no UI code belongs here. */
public final class SimulationService {
    private final PortfolioPricer pricer = new PortfolioPricer();
    private final RiskEngine risk = new RiskEngine(
            pricer, new PnLCalculator(pricer), new MonteCarloVaR(), new ExpectedShortfall());

    public SimulationReport run(SimulationRequest request) {
        return run(request, ignored -> {});
    }

    public SimulationReport run(SimulationRequest request, IntConsumer progress) {
        Objects.requireNonNull(request);
        Objects.requireNonNull(progress);
        Checks.checkCancelled();
        pricer.value(request.getPortfolio(), request.getInitialState());
        CorrelationEngine correlation = new CorrelationEngine(
                List.copyOf(request.getParameters().getSymbols()), request.getCorrelation());
        DiscretizationScheme<GBMModel> scheme = switch (request.getScheme()) {
            case EXACT -> new ExactGBMScheme();
            case EULER_MARUYAMA -> new EulerMaruyamaScheme<>();
        };
        MonteCarloEngine engine = request.getExecution() == SimulationRequest.Execution.PARALLEL
                ? new ParallelMonteCarloEngine(scheme, correlation)
                : new SequentialMonteCarloEngine(scheme, correlation);
        MonteCarloResult raw = engine.simulate(request.getInitialState(), request.getParameters(),
                percent -> progress.accept(percent * 9 / 10));
        Checks.checkCancelled();
        SimulationResult result = risk.analyze(request.getPortfolio(), request.getInitialState(),
                raw.getScenarios(), request.getConfidenceLevels());
        Checks.checkCancelled();
        progress.accept(100);
        return new SimulationReport(raw, result);
    }
}
