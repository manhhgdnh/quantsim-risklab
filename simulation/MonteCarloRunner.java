package simulation;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.IntConsumer;
import model.MarketState;
import model.MonteCarloResult;
import model.SamplePath;
import model.SimulationParameters;
import model.SimulationScenario;
import util.Checks;

/** Common scheduling and reduction code for the two public engines. */
final class MonteCarloRunner {
    private final DiscretizationScheme<GBMModel> scheme;
    private final CorrelationEngine correlation;

    MonteCarloRunner(DiscretizationScheme<GBMModel> scheme, CorrelationEngine correlation) {
        this.scheme = Objects.requireNonNull(scheme);
        this.correlation = Objects.requireNonNull(correlation);
    }

    MonteCarloResult run(MarketState initial, SimulationParameters p,
                         boolean parallel, IntConsumer progress) {
        Objects.requireNonNull(initial);
        Objects.requireNonNull(p);
        Objects.requireNonNull(progress);
        Checks.checkCancelled();
        long start = System.nanoTime();
        GBMModel model = new GBMModel(p.getAssets());
        List<SimulationWorker> workers = new ArrayList<>();
        int m = p.getNumberOfPaths();
        for (int first = 0, id = 0; first < m; id++) {
            Checks.checkCancelled();
            int limit = (int) Math.min((long) first + p.getChunkSize(), m);
            workers.add(new SimulationWorker(id, first, limit, model, scheme, correlation, initial, p));
            first = limit;
        }

        List<SimulationScenario> scenarios = new ArrayList<>(m);
        List<SamplePath> paths = new ArrayList<>(p.getSamplePathCount());
        SimulationStatistics statistics = new SimulationStatistics(model.dimension());
        List<Future<ChunkResult>> futures = new ArrayList<>();
        ExecutorService pool = null;
        progress.accept(0);
        Checks.checkCancelled();
        try {
            if (parallel) {
                pool = Executors.newFixedThreadPool(Math.min(p.getNumberOfThreads(), workers.size()));
                for (SimulationWorker worker : workers) futures.add(pool.submit(worker));
            }
            for (int i = 0; i < workers.size(); i++) {
                Checks.checkCancelled();
                // Waiting in submission order also fixes the order of floating-point reductions.
                ChunkResult chunk = parallel ? futures.get(i).get() : workers.get(i).call();
                if (chunk.id() != i) throw new IllegalStateException("Unexpected chunk order");
                scenarios.addAll(chunk.scenarios());
                paths.addAll(chunk.paths());
                statistics.merge(chunk.statistics());
                progress.accept((int) (99L * scenarios.size() / m));
            }
            Checks.checkCancelled();
            MonteCarloResult result = new MonteCarloResult(scenarios, paths,
                    statistics.snapshot(model.getSymbols()), p, initial,
                    correlation.getMatrix(), scheme.getClass().getSimpleName(),
                    System.nanoTime() - start);
            progress.accept(100);
            return result;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new CancellationException("Simulation interrupted");
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException runtime) throw runtime;
            if (cause instanceof Error error) throw error;
            throw new IllegalStateException("Worker failed", cause);
        } finally {
            for (Future<ChunkResult> future : futures) {
                if (!future.isDone()) future.cancel(true);
            }
            if (pool != null) pool.shutdownNow();
        }
    }
}
