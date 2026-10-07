package cli;

import application.SimulationReport;
import finance.Portfolio;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import model.MonteCarloResult;
import model.SamplePath;

/** Simple text exports; numeric conversions do not depend on the machine locale. */
public final class CsvExporter {
    private CsvExporter() {}

    public static void write(Path folder, SimulationReport report, Portfolio portfolio) throws IOException {
        Files.createDirectories(folder);
        MonteCarloResult raw = report.simulation();
        double[] pnl = report.risk().getPnlDistribution();
        try (BufferedWriter out = writer(folder.resolve("pnl.csv"))) {
            out.write("scenarioId,pnl,loss\n");
            for (int i = 0; i < pnl.length; i++) {
                out.write(raw.getScenarios().get(i).getScenarioId() + "," + pnl[i] + "," + (-pnl[i]) + "\n");
            }
        }
        try (BufferedWriter out = writer(folder.resolve("risk.csv"))) {
            out.write("confidence,var,es\n");
            for (double alpha : report.risk().getValueAtRisk().keySet()) {
                out.write(alpha + "," + report.risk().getValueAtRisk(alpha)
                        + "," + report.risk().getExpectedShortfall(alpha) + "\n");
            }
        }
        try (BufferedWriter out = writer(folder.resolve("sample_paths.csv"))) {
            out.write("scenarioId,time,symbol,price\n");
            for (SamplePath path : raw.getSamplePaths()) {
                for (int k = 0; k < path.size(); k++) {
                    for (int i = 0; i < path.getSymbols().size(); i++) {
                        out.write(path.getScenarioId() + "," + path.getTime(k) + ","
                                + quote(path.getSymbols().get(i)) + "," + path.getValue(k, i) + "\n");
                    }
                }
            }
        }
        String metadata = "codeVersion=" + System.getProperty("quantsim.version", "local")
                + "\njava=" + System.getProperty("java.version")
                + "\nrng=SplittableRandom/BoxMuller/scenario-seed-v1"
                + "\nscheme=" + raw.getScheme() + "\n" + raw.getParameters()
                + "\ninitial=" + raw.getInitialState()
                + "\nportfolio=" + portfolio
                + "\nassetOrder=" + raw.getStatistics().getSymbols()
                + "\ncorrelation=" + Arrays.deepToString(raw.getCorrelation())
                + "\nengineNanos=" + raw.getElapsedNanos() + "\n";
        Files.writeString(folder.resolve("metadata.txt"), metadata, StandardCharsets.UTF_8);
    }

    private static BufferedWriter writer(Path file) throws IOException {
        return Files.newBufferedWriter(file, StandardCharsets.UTF_8);
    }

    private static String quote(String text) {
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }
}
