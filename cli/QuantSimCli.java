package cli;

import application.SimulationReport;
import application.SimulationRequest;
import application.SimulationService;
import finance.Portfolio;
import finance.PortfolioPricer;
import finance.Position;
import finance.Stock;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import model.MarketState;
import model.SimulationParameters;
import risk.StressTest;

/** Usage: QuantSimCli [paths] [SEQUENTIAL|PARALLEL] [EXACT|EULER_MARUYAMA]. */
public final class QuantSimCli {
    public static void main(String[] args) throws Exception {
        int paths = args.length > 0 ? Integer.parseInt(args[0]) : 20_000;
        var execution = args.length > 1 ? SimulationRequest.Execution.valueOf(args[1])
                : SimulationRequest.Execution.SEQUENTIAL;
        var scheme = args.length > 2 ? SimulationRequest.Scheme.valueOf(args[2])
                : SimulationRequest.Scheme.EXACT;
        MarketState initial = new MarketState(0, Map.of("A", 100.0, "B", 80.0));
        Portfolio portfolio = new Portfolio(List.of(
                new Position(new Stock("A"), 10), new Position(new Stock("B"), -4)));
        SimulationParameters parameters = new SimulationParameters(
                1, 128, paths, 2026, 4,
                Map.of("A", 0.05, "B", 0.02), Map.of("A", 0.2, "B", 0.3),
                Math.min(3, paths), 256);
        SimulationRequest request = new SimulationRequest(portfolio, initial, parameters,
                List.of("A", "B"), new double[][]{{1, 0.6}, {0.6, 1}},
                new double[]{0.95, 0.99}, scheme, execution);
        SimulationReport report = new SimulationService().run(request);
        System.out.println(parameters);
        System.out.println("Execution=" + execution + ", scheme=" + scheme);
        System.out.println(report.risk());
        var statistics = report.simulation().getStatistics();
        for (int i = 0; i < statistics.getSymbols().size(); i++) {
            System.out.printf(Locale.ROOT, "%s: mean=%.6f",
                    statistics.getSymbols().get(i), statistics.getMean(i));
            if (statistics.getCount() > 1) {
                System.out.printf(Locale.ROOT, ", variance=%.6f, SE(mean)=%.6f",
                        statistics.getVariance(i), statistics.getStandardError(i));
            }
            System.out.println();
        }
        double stress = new StressTest(new PortfolioPricer()).computePnL(
                portfolio, initial, Map.of("A", -0.2, "B", -0.1));
        System.out.println("Stress PnL=" + stress);
        CsvExporter.write(Path.of("results", "demo"), report, portfolio);
        System.out.printf(Locale.ROOT, "Engine time=%.3f s; exports: results/demo%n",
                report.simulation().getElapsedNanos() / 1e9);
    }
}
