package validation;

import java.io.BufferedWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import model.*;
import risk.*;
import simulation.*;

/** Reproducible scientific checks and CSV output, separate from the application GUI. */
public final class NumericalValidation {
    private static final List<String> SYMBOLS = List.of("A", "B");
    private static final MarketState INITIAL = new MarketState(0, Map.of("A", 100.0, "B", 80.0));
    private static final double[][] R = {{1, .6}, {.6, 1}};

    public static void main(String[] args) throws Exception {
        Path folder = Path.of("results", "validation");
        Files.createDirectories(folder);
        momentsAndRisk(folder);
        convergence(folder);
        benchmark(folder);
        System.out.println("Numerical validation complete: " + folder);
    }

    private static SimulationParameters parameters(int paths, int steps, int threads) {
        return new SimulationParameters(1, steps, paths, 2026, threads,
                Map.of("A", .05, "B", .02), Map.of("A", .2, "B", .3), 0, 256);
    }

    private static MonteCarloEngine engine(boolean parallel) {
        CorrelationEngine correlation = new CorrelationEngine(SYMBOLS, R);
        return parallel ? new ParallelMonteCarloEngine(new ExactGBMScheme(), correlation)
                : new SequentialMonteCarloEngine(new ExactGBMScheme(), correlation);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void row(BufferedWriter out, String name, double observed,
                            double reference, double standardError) throws Exception {
        out.write(String.format(Locale.ROOT, "%s,%.17g,%.17g,%.17g%n",
                name, observed, reference, standardError));
        require(Math.abs(observed - reference) <= 5 * standardError,
                name + " outside the fixed 5-SE validation band");
    }

    private static double moment(double s, double mu, double sigma, int order) {
        return Math.pow(s, order) * Math.exp(order * mu + .5 * order * (order - 1) * sigma * sigma);
    }

    private static void momentsAndRisk(Path folder) throws Exception {
        int m = 60_000;
        MonteCarloResult raw = engine(true).simulate(INITIAL, parameters(m, 32, 4));
        double[] s0 = {100, 80}, mu = {.05, .02}, sigma = {.2, .3};
        try (BufferedWriter out = Files.newBufferedWriter(folder.resolve("moments_risk.csv"))) {
            out.write("quantity,estimate,reference,standardError\n");
            for (int i = 0; i < 2; i++) {
                double mean = moment(s0[i], mu[i], sigma[i], 1);
                double variance = mean * mean * Math.expm1(sigma[i] * sigma[i]);
                double central4 = moment(s0[i], mu[i], sigma[i], 4)
                        - 4 * mean * moment(s0[i], mu[i], sigma[i], 3)
                        + 6 * mean * mean * moment(s0[i], mu[i], sigma[i], 2)
                        - 3 * Math.pow(mean, 4);
                double varianceSE = Math.sqrt(
                        (central4 - (m - 3.0) / (m - 1.0) * variance * variance) / m);
                row(out, "mean_" + SYMBOLS.get(i), raw.getStatistics().getMean(i), mean,
                        Math.sqrt(variance / m));
                row(out, "variance_" + SYMBOLS.get(i), raw.getStatistics().getVariance(i), variance, varianceSE);
            }

            double[] losses = new double[m];
            double meanX = 0, meanY = 0, m2x = 0, m2y = 0, covarianceSum = 0;
            SimulationStatistics esInfluence = new SimulationStatistics(1);
            double referenceVaR = 25.841888138494255;
            double referenceES = 31.605528271087806;
            for (int i = 0; i < m; i++) {
                MarketState terminal = raw.getScenarios().get(i).getTerminalState();
                double x = Math.log(terminal.getPrice("A") / 100);
                double y = Math.log(terminal.getPrice("B") / 80);
                double dx = x - meanX, dy = y - meanY;
                meanX += dx / (i + 1);
                meanY += dy / (i + 1);
                m2x += dx * (x - meanX);
                m2y += dy * (y - meanY);
                covarianceSum += dx * (y - meanY);
                losses[i] = 100 - terminal.getPrice("A");
                esInfluence.add(new double[]{Math.max(losses[i] - referenceVaR, 0) / .05});
            }
            double rho = covarianceSum / Math.sqrt(m2x * m2y);
            double fisherObserved = .5 * Math.log((1 + rho) / (1 - rho));
            double fisherReference = .5 * Math.log(1.6 / .4);
            row(out, "fisher_logreturn_correlation", fisherObserved, fisherReference,
                    1 / Math.sqrt(m - 3.0));

            // Closed-form long-stock references for S0=100, mu=.05, sigma=.2, H=1.
            // z=Phi^-1(.05)=-1.6448536269514722; Phi(z-.2)=.03252941699086175.
            double z = -1.6448536269514722;
            double density = Math.exp(-z * z / 2) / Math.sqrt(2 * Math.PI)
                    / ((100 - referenceVaR) * .2);
            double quantileSE = Math.sqrt(.95 * .05 / m) / density;
            row(out, "VaR95_one_long_stock", new MonteCarloVaR().compute(losses, .95),
                    referenceVaR, quantileSE);
            row(out, "ES95_one_long_stock", new ExpectedShortfall().compute(losses, .95),
                    referenceES, esInfluence.snapshot(List.of("influence")).getStandardError(0));
        }
        System.out.println("PASS: GBM moments, log-return correlation, analytical VaR/ES checks");
    }

    private static void convergence(Path folder) throws Exception {
        int paths = 20_000, fineSteps = 256;
        int[] levels = {16, 32, 64, 128, 256};
        SimulationStatistics[] statistics = new SimulationStatistics[levels.length];
        long[] negativePaths = new long[levels.length];
        for (int i = 0; i < levels.length; i++) statistics[i] = new SimulationStatistics(3);
        GBMModel model = new GBMModel(List.of(new AssetParameters("A", .2, .4)));
        var scheme = new EulerMaruyamaScheme<GBMModel>();
        RandomStreamFactory streams = new RandomStreamFactory();
        for (int id = 0; id < paths; id++) {
            GaussianSource random = streams.create(9123, id);
            double[] fine = new double[fineSteps];
            double w = 0;
            for (int k = 0; k < fineSteps; k++) {
                fine[k] = random.nextGaussian() / Math.sqrt(fineSteps);
                w += fine[k];
            }
            double exact = Math.exp(.12 + .4 * w);
            for (int level = 0; level < levels.length; level++) {
                int n = levels[level], block = fineSteps / n;
                double h = 1.0 / n;
                double[] state = {1}, next = new double[1], dw = new double[1];
                boolean negative = false;
                for (int k = 0; k < n; k++) {
                    dw[0] = 0;
                    for (int j = 0; j < block; j++) dw[0] += fine[k * block + j];
                    scheme.step(model, k * h, state, h, dw, next);
                    double[] swap = state; state = next; next = swap;
                    negative |= state[0] <= 0;
                }
                if (negative) negativePaths[level]++;
                double error = state[0] - exact;
                statistics[level].add(new double[]{error * error, error, error * (state[0] + exact)});
            }
        }
        double firstRms = 0, lastRms = 0;
        try (BufferedWriter out = Files.newBufferedWriter(folder.resolve("convergence.csv"))) {
            out.write("steps,h,strongRMS,weak1,weak1SE,weak2,weak2SE,referenceWeak2,negativePaths\n");
            for (int i = 0; i < levels.length; i++) {
                int n = levels[i];
                double h = 1.0 / n;
                var s = statistics[i].snapshot(List.of("squaredError", "weak1", "weak2"));
                double rms = Math.sqrt(s.getMean(0));
                if (i == 0) firstRms = rms;
                lastRms = rms;
                double weak1Reference = Math.pow(1 + .2 * h, n) - Math.exp(.2);
                double weak2Reference = Math.pow(1 + .56 * h + .04 * h * h, n) - Math.exp(.56);
                require(Math.abs(s.getMean(1) - weak1Reference) <= 5 * s.getStandardError(1),
                        "Coupled weak first moment at N=" + n);
                require(Math.abs(s.getMean(2) - weak2Reference) <= 5 * s.getStandardError(2),
                        "Coupled weak second moment at N=" + n);
                out.write(String.format(Locale.ROOT, "%d,%.17g,%.17g,%.17g,%.17g,%.17g,%.17g,%.17g,%d%n",
                        n, h, rms, s.getMean(1), s.getStandardError(1),
                        s.getMean(2), s.getStandardError(2), weak2Reference, negativePaths[i]));
            }
        }
        double slope = Math.log(firstRms / lastRms) / Math.log(16);
        require(slope > .35 && slope < .65, "Unexpected strong convergence slope: " + slope);
        System.out.printf(Locale.ROOT, "PASS: coupled convergence; strong slope=%.4f%n", slope);
    }

    private static void benchmark(Path folder) throws Exception {
        engine(false).simulate(INITIAL, parameters(4_000, 128, 1));
        engine(true).simulate(INITIAL, parameters(4_000, 128, 4));
        double baseline = 0;
        try (BufferedWriter out = Files.newBufferedWriter(folder.resolve("benchmark.csv"))) {
            out.write("mode,threads,paths,steps,medianSeconds,speedup\n");
            for (int threads : new int[]{0, 1, 2, 4}) {
                boolean parallel = threads != 0;
                double[] seconds = new double[3];
                for (int repetition = 0; repetition < seconds.length; repetition++) {
                    seconds[repetition] = engine(parallel)
                            .simulate(INITIAL, parameters(20_000, 128, Math.max(1, threads)))
                            .getElapsedNanos() / 1e9;
                }
                Arrays.sort(seconds);
                double median = seconds[1];
                if (!parallel) baseline = median;
                out.write(String.format(Locale.ROOT, "%s,%d,20000,128,%.9f,%.6f%n",
                        parallel ? "parallel" : "sequential", Math.max(1, threads), median, baseline / median));
            }
        }
        Files.writeString(folder.resolve("environment.txt"),
                "Java=" + System.getProperty("java.version")
                + "\nOS=" + System.getProperty("os.name")
                + "\nprocessors=" + Runtime.getRuntime().availableProcessors()
                + "\nseed=2026; chunkSize=256; benchmark includes executor setup\n");
    }
}
