package simulation;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import model.AssetParameters;

/** dS_i = mu_i S_i dt + sigma_i S_i dW_i, with constant coefficients. */
public final class GBMModel implements StochasticModel {
    private final List<AssetParameters> assets;
    private final List<String> symbols;

    public GBMModel(List<AssetParameters> assets) {
        this.assets = List.copyOf(assets).stream()
                .sorted(Comparator.comparing(AssetParameters::symbol)).toList();
        if (this.assets.isEmpty()) throw new IllegalArgumentException("Empty model");
        symbols = this.assets.stream().map(AssetParameters::symbol).toList();
        if (new HashSet<>(symbols).size() != symbols.size()) {
            throw new IllegalArgumentException("Duplicate assets");
        }
    }

    @Override public int dimension() { return assets.size(); }
    @Override public List<String> getSymbols() { return symbols; }
    public double getDrift(int asset) { return assets.get(asset).drift(); }
    public double getVolatility(int asset) { return assets.get(asset).volatility(); }

    @Override
    public double drift(int asset, double time, double[] state) {
        return getDrift(asset) * state[asset];
    }

    @Override
    public double diffusionDiagonal(int asset, double time, double[] state) {
        return getVolatility(asset) * state[asset];
    }
}
