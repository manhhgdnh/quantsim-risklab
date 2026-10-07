package validation;

import application.SimulationRequest;
import application.SimulationService;
import finance.*;
import java.util.*;
import java.util.concurrent.CancellationException;
import model.*;
import risk.*;
import simulation.*;

/** Deterministic regression checks, runnable without a test-library dependency. */
public final class CoreChecks {
    private static int checks;

    public static void main(String[] args) {
        dataAndRisk();
        schemesAndCorrelation();
        integrationAndParallel();
        System.out.println("PASS: " + checks + " core checks");
    }

    private static void check(boolean condition, String name) {
        if (!condition) throw new AssertionError(name);
        checks++;
    }

    private static void near(double actual, double expected, double tolerance, String name) {
        check(Double.isFinite(actual) && Math.abs(actual - expected)
                <= tolerance * Math.max(1, Math.abs(expected)), name + ": " + actual + " vs " + expected);
    }

    private static void expect(Class<? extends Throwable> type, Runnable action) {
        try {
            action.run();
        } catch (Throwable error) {
            check(type.isInstance(error), "Expected " + type + ", got " + error);
            return;
        }
        throw new AssertionError("Missing " + type.getSimpleName());
    }

    private static void dataAndRisk() {
        Map<String, Double> prices = new HashMap<>(Map.of(" A ", 100.0));
        MarketState state = new MarketState(0, prices);
        prices.put(" A ", 999.0);
        near(new Stock(" A ").value(state), 100, 0, "normalized symbol and defensive map");
        expect(UnsupportedOperationException.class, () -> state.getPrices().clear());
        expect(IllegalArgumentException.class, () -> new MarketState(0, Map.of("A", 1.0, " A ", 2.0)));
        expect(IllegalArgumentException.class, () -> new Stock("\u2003"));
        expect(IllegalArgumentException.class, () -> new Position(new Stock("A"), Double.NaN));
        expect(IllegalArgumentException.class, () -> new Portfolio(List.of()));
        expect(IllegalArgumentException.class, () -> new SimulationParameters(1, 1, 1, 1, 1,
                Map.of("A", .1, " A ", .2), Map.of("A", .2)));
        Portfolio longPosition = new Portfolio(List.of(new Position(new Stock("A"), 2)));
        Portfolio shortPosition = new Portfolio(List.of(new Position(new Stock("A"), -2)));
        StressTest stress = new StressTest(new PortfolioPricer());
        near(stress.computePnL(longPosition, state, Map.of(" A ", -.2)), -40, 1e-14, "long stress");
        near(stress.computePnL(shortPosition, state, Map.of("A", -.2)), 40, 1e-14, "short stress");
        near(stress.computeStressedValue(longPosition, state, Map.of("A", -1.0)), 0, 0, "-100% stress");
        expect(IllegalArgumentException.class, () -> stress.applyShocks(state, Map.of("A", -1.1)));
        expect(IllegalArgumentException.class, () -> stress.applyShocks(state, Map.of("X", .1)));
        expect(ArithmeticException.class, () -> new PortfolioPricer().value(
                longPosition, new MarketState(0, Map.of("A", 1e308))));

        RiskMeasure var = new MonteCarloVaR(), es = new ExpectedShortfall();
        double[] losses = {100, -10, 20, 0}, original = losses.clone();
        near(var.compute(losses, .75), 20, 0, "VaR");
        near(es.compute(losses, .75), 100, 1e-14, "integer tail");
        near(es.compute(losses, .625), 220.0 / 3, 1e-14, "fractional tail");
        near(es.compute(new double[]{1, 1, 1, 10}, .5), 5.5, 1e-14, "ties");
        near(es.compute(new double[]{100, 100, 100}, Math.nextDown(1.0)), 100, 0, "tiny tail");
        near(es.compute(new double[]{1e308, 1e308, 1e308}, .25), 1e308, 1e-14, "scaled ES");
        near(es.compute(new double[]{-40, -30, -20, -10}, .75), -10, 1e-14, "signed ES");
        near(es.compute(new double[]{-Double.MAX_VALUE, Double.MAX_VALUE}, .25),
                Double.MAX_VALUE / 3, 1e-14, "mixed extreme losses");
        check(Arrays.equals(losses, original), "risk input unchanged");
        for (RiskMeasure measure : List.of(var, es)) {
            expect(NullPointerException.class, () -> measure.compute(null, .95));
            expect(IllegalArgumentException.class, () -> measure.compute(new double[0], .95));
            expect(IllegalArgumentException.class, () -> measure.compute(new double[]{Double.NaN}, .95));
            expect(IllegalArgumentException.class, () -> measure.compute(losses, 1));
        }
        SimulationResult result = new SimulationResult(100, losses, Map.of(.75, 20.0), Map.of(.75, 100.0));
        losses[0] = 777;
        double[] returned = result.getPnlDistribution();
        returned[0] = 888;
        near(result.getPnlDistribution()[0], 100, 0, "result array copies");
        expect(UnsupportedOperationException.class, () -> result.getValueAtRisk().clear());

        PortfolioPricer pricer = new PortfolioPricer();
        RiskEngine risk = new RiskEngine(pricer, new PnLCalculator(pricer), var, es);
        var s1 = new SimulationScenario(0, new MarketState(1, Map.of("A", 80.0)));
        var s2 = new SimulationScenario(1, new MarketState(2, Map.of("A", 70.0)));
        expect(IllegalArgumentException.class, () -> risk.analyze(longPosition, state, List.of(s1, s2), new double[]{.95}));
        expect(IllegalArgumentException.class, () -> risk.analyze(longPosition, state, List.of(s1, s1), new double[]{.95}));
        expect(IllegalArgumentException.class, () -> risk.analyze(longPosition, state, List.of(s1), new double[]{.95, .95}));
    }

    private static void schemesAndCorrelation() {
        GBMModel model = new GBMModel(List.of(new AssetParameters("A", .05, .2)));
        double[] state = {100}, dw = {.1}, next = new double[1];
        new ExactGBMScheme().step(model, 0, state, .25, dw, next);
        near(next[0], 100 * Math.exp(.03 * .25 + .2 * .1), 1e-14, "exact step");
        new EulerMaruyamaScheme<GBMModel>().step(model, 0, state, .25, dw, next);
        near(next[0], 103.25, 1e-14, "Euler step");
        near(state[0], 100, 0, "scheme input unchanged");
        expect(IllegalArgumentException.class, () -> new ExactGBMScheme().step(model, 0, state, .1, dw, state));
        new EulerMaruyamaScheme<GBMModel>().step(model, 0, state, 1, new double[]{-10}, next);
        check(next[0] < 0, "Euler is not silently clipped");

        double[][] r = {{1, .6}, {.6, 1}};
        CorrelationEngine correlation = new CorrelationEngine(List.of("A", "B"), r);
        r[0][1] = 0;
        double[][] l = correlation.getLowerFactor();
        near(l[0][0] * l[1][0], .6, 1e-14, "Cholesky off diagonal");
        near(l[1][0] * l[1][0] + l[1][1] * l[1][1], 1, 1e-14, "Cholesky diagonal");
        l[0][0] = 999;
        near(correlation.getLowerFactor()[0][0], 1, 0, "factor defensive copy");
        expect(InvalidCorrelationMatrixException.class, () -> new CorrelationEngine(
                List.of("A", "B"), new double[][]{{1, 1}, {1, 1}}));
        expect(InvalidCorrelationMatrixException.class, () -> new CorrelationEngine(
                List.of("A", "B"), new double[][]{{1, .2}, {.3, 1}}));
        expect(InvalidCorrelationMatrixException.class, () -> new CorrelationEngine(
                List.of("A", "B"), new double[][]{{1, Double.NaN}, {0, 1}}));

        RandomStreamFactory factory = new RandomStreamFactory();
        GaussianSource a = factory.create(42, 7), b = factory.create(42, 7);
        boolean same = true;
        for (int i = 0; i < 100; i++) same &= Double.compare(a.nextGaussian(), b.nextGaussian()) == 0;
        check(same, "same scenario stream");
        check(factory.create(42, 7).nextGaussian() != factory.create(42, 8).nextGaussian(), "different scenario stream");
        SimulationStatistics first = new SimulationStatistics(1), second = new SimulationStatistics(1);
        first.add(new double[]{1}); first.add(new double[]{2});
        second.add(new double[]{3}); second.add(new double[]{4});
        first.merge(second);
        var snapshot = first.snapshot(List.of("x"));
        near(snapshot.getMean(0), 2.5, 0, "merged Welford mean");
        near(snapshot.getVariance(0), 5.0 / 3, 1e-14, "merged Welford variance");
    }

    private static SimulationParameters parameters(int threads) {
        return new SimulationParameters(1, 16, 513, 42, threads,
                Map.of("A", .05, "B", .02), Map.of("A", .2, "B", .3), 3, 64);
    }

    private static void integrationAndParallel() {
        MarketState initial = new MarketState(.5, Map.of("A", 100.0, "B", 80.0));
        CorrelationEngine c = new CorrelationEngine(List.of("A", "B"), new double[][]{{1, .4}, {.4, 1}});
        Portfolio portfolio = new Portfolio(List.of(new Position(new Stock("A"), 2), new Position(new Stock("B"), -1)));
        SimulationService service = new SimulationService();
        for (SimulationRequest.Scheme selected : SimulationRequest.Scheme.values()) {
            var request = new SimulationRequest(portfolio, initial, parameters(1),
                    List.of("B", "A"), new double[][]{{1, .4}, {.4, 1}}, new double[]{.95},
                    selected, SimulationRequest.Execution.SEQUENTIAL);
            var base = service.run(request);
            for (int threads : new int[]{1, 2, 4}) {
                var parallel = service.run(new SimulationRequest(portfolio, initial, parameters(threads),
                        List.of("A", "B"), c.getMatrix(), new double[]{.95},
                        selected, SimulationRequest.Execution.PARALLEL));
                check(base.simulation().getScenarios().equals(parallel.simulation().getScenarios()),
                        "terminal reproducibility " + selected + "/" + threads);
                check(base.risk().equals(parallel.risk()), "risk reproducibility");
                for (int i = 0; i < 2; i++) {
                    near(parallel.simulation().getStatistics().getMean(i),
                            base.simulation().getStatistics().getMean(i), 0, "bitwise mean");
                    near(parallel.simulation().getStatistics().getVariance(i),
                            base.simulation().getStatistics().getVariance(i), 0, "bitwise variance");
                }
                check(Arrays.deepEquals(base.simulation().getSamplePaths().get(0).getValues(),
                        parallel.simulation().getSamplePaths().get(0).getValues()), "sample path reproducibility");
            }
            check(base.simulation().getScenarios().size() == 513, "partial final chunk");
            near(base.simulation().getScenarios().get(512).getTerminalState().getTime(), 1.5, 0, "relative horizon");
            check(base.simulation().getSamplePaths().get(0).size() == 17, "N + 1 points");
        }
        for (MonteCarloEngine engine : List.of(new SequentialMonteCarloEngine(new ExactGBMScheme(), c),
                new ParallelMonteCarloEngine(new ExactGBMScheme(), c))) {
            try {
                expect(CancellationException.class, () -> engine.simulate(initial, parameters(2), progress -> {
                    if (progress > 0 && progress < 100) Thread.currentThread().interrupt();
                }));
            } finally {
                Thread.interrupted(); // Reset the test thread before the next check.
            }
        }
        DiscretizationScheme<GBMModel> failing = (model, time, state, dt, dw, next) -> {
            throw new ArithmeticException("test worker failure");
        };
        expect(ArithmeticException.class, () ->
                new ParallelMonteCarloEngine(failing, c).simulate(initial, parameters(2)));

        var p3 = new SimulationParameters(1, 2, 2, 7, 1,
                Map.of("A", .1, "B", .1, "C", .1), Map.of("A", .2, "B", .2, "C", .2));
        var request3 = new SimulationRequest(portfolio,
                new MarketState(0, Map.of("A", 100.0, "B", 80.0, "C", 60.0)), p3,
                List.of("C", "A", "B"), new double[][]{{1, .3, .4}, {.3, 1, .2}, {.4, .2, 1}},
                new double[]{.95}, SimulationRequest.Scheme.EXACT, SimulationRequest.Execution.SEQUENTIAL);
        check(Arrays.deepEquals(request3.getCorrelation(),
                new double[][]{{1, .2, .3}, {.2, 1, .4}, {.3, .4, 1}}), "three-asset matrix permutation");
        var deterministic = new SimulationParameters(1, 4, 1, 7, 1,
                Map.of("A", .05), Map.of("A", 0.0), 1, 64);
        var single = new SequentialMonteCarloEngine(new ExactGBMScheme(),
                new CorrelationEngine(List.of("A"), new double[][]{{1}}))
                .simulate(new MarketState(0, Map.of("A", 100.0)), deterministic);
        near(single.getScenarios().get(0).getTerminalState().getPrice("A"),
                100 * Math.exp(.05), 1e-13, "zero volatility exact path");
        expect(IllegalStateException.class, () -> single.getStatistics().getVariance(0));
        SamplePath sample = single.getSamplePaths().get(0);
        sample.getValues()[0][0] = 999;
        sample.getTimes()[0] = 999;
        near(sample.getValue(0, 0), 100, 0, "sample path defensive values");
        near(sample.getTime(0), 0, 0, "sample path defensive times");
    }
}
