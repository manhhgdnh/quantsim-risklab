package model;

import util.Checks;

/** Constant GBM coefficients: drift per year and volatility per square-root year. */
public record AssetParameters(String symbol, double drift, double volatility) {
    public AssetParameters {
        symbol = Checks.symbol(symbol);
        Checks.finite(drift, "drift");
        Checks.finite(volatility, "volatility");
        if (volatility < 0) throw new IllegalArgumentException("Negative volatility");
    }
}