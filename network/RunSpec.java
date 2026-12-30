package network;

import application.SimulationRequest;
import application.SimulationRequest.Scheme;
import finance.Portfolio;
import finance.Position;
import finance.Stock;
import model.MarketState;
import model.SimulationParameters;
import simulation.CorrelationEngine;

import java.util.*;

/** Network inputs, in row order. Rates are annual fractions, time is in years. */
public record RunSpec(List<Asset> assets, double[][] correlation, double horizon,
                      int steps, int paths, long seed, int threads, Scheme scheme) {
    public static final int MAX_ASSETS = 16, MAX_PATHS = 2_000_000, MAX_THREADS = 8;
    public record Asset(String symbol, double price, double quantity, double drift, double volatility) {
        public Asset {
            symbol = symbol.strip();
            if (!symbol.matches("[A-Za-z0-9._-]{1,24}"))
                throw new IllegalArgumentException("Symbole invalide : 1 à 24 caractères (A-Z, a-z, 0-9, . _ -).");
            if (!Double.isFinite(price) || price <= 0 || !Double.isFinite(quantity) || quantity <= 0)
                throw new IllegalArgumentException(symbol + " : prix et quantité strictement positifs requis.");
            if (!Double.isFinite(drift) || !Double.isFinite(volatility) || volatility < 0)
                throw new IllegalArgumentException(symbol + " : dérive finie et volatilité positive ou nulle requises.");
        }
    }

    public RunSpec {
        assets = List.copyOf(assets);
        int d = assets.size();
        if (d < 1 || d > MAX_ASSETS) throw new IllegalArgumentException("De 1 à 16 actions requises.");
        if (!Double.isFinite(horizon) || horizon <= 0 || steps < 1 || steps > 4096)
            throw new IllegalArgumentException("Horizon positif et 1 à 4 096 pas requis.");
        if (paths < 1 || paths > MAX_PATHS || threads < 1 || threads > MAX_THREADS)
            throw new IllegalArgumentException("Choisir 1 à 2 000 000 scénarios et 1 à 8 threads.");
        if ((long) paths * steps * d * d > 2_304_000_000L || (long) paths * d > 6_000_000L)
            throw new IllegalArgumentException("Charge excessive : réduire les scénarios, les pas ou les actifs.");
        Objects.requireNonNull(scheme);
        List<String> symbols = assets.stream().map(Asset::symbol).toList();
        if (new HashSet<>(symbols).size() != d)
            throw new IllegalArgumentException("Chaque symbole doit être unique.");
        correlation = new CorrelationEngine(symbols, correlation).getMatrix();
    }

    @Override public double[][] correlation() {
        return Arrays.stream(correlation).map(double[]::clone).toArray(double[][]::new);
    }

    /** Preserve both matrix axes when the engine sorts symbols. */
    public SimulationRequest toRequest() {
        Map<String, Double> prices = new HashMap<>(), mu = new HashMap<>(), sigma = new HashMap<>();
        List<Position> positions = new ArrayList<>();
        for (Asset a : assets) {
            prices.put(a.symbol, a.price);
            mu.put(a.symbol, a.drift);
            sigma.put(a.symbol, a.volatility);
            positions.add(new Position(new Stock(a.symbol), a.quantity));
        }
        var parameters = new SimulationParameters(horizon, steps, paths, seed, threads, mu, sigma);
        return new SimulationRequest(new Portfolio(positions), new MarketState(0, prices), parameters,
                assets.stream().map(Asset::symbol).toList(), correlation, new double[]{.95, .99},
                scheme, threads == 1 ? SimulationRequest.Execution.SEQUENTIAL : SimulationRequest.Execution.PARALLEL);
    }

    public static RunSpec example() {
        return new RunSpec(List.of(new Asset("AIR", 150, 40, .05, .22),
                new Asset("OR", 380, 15, .04, .18), new Asset("SAN", 90, 50, .03, .16)),
                new double[][]{{1,.35,.2},{.35,1,.25},{.2,.25,1}},
                1, 128, 20_000, 2026, 4, Scheme.EXACT);
    }
}
