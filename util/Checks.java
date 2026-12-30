package util;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/** Small validation helpers shared by the data and calculation classes. */
public final class Checks {
    private Checks() {}

    public static String symbol(String value) {
        String result = Objects.requireNonNull(value, "symbol").strip();
        if (result.isEmpty()) throw new IllegalArgumentException("Blank symbol");
        return result;
    }

    public static double finite(double value, String name) {
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException(name + " must be finite");
        }
        return value;
    }

    public static double result(double value, String operation) {
        if (!Double.isFinite(value)) {
            throw new ArithmeticException("Non-finite result: " + operation);
        }
        return value;
    }

    public static Map<String, Double> assetMap(
            Map<String, Double> input, String name, boolean nonNegative) {
        Objects.requireNonNull(input, name);
        if (input.isEmpty()) throw new IllegalArgumentException(name + " is empty");
        Map<String, Double> copy = new TreeMap<>();
        for (var entry : input.entrySet()) {
            String key = symbol(entry.getKey());
            double value = finite(Objects.requireNonNull(entry.getValue(), name), name);
            if (nonNegative && value < 0) {
                throw new IllegalArgumentException(name + ": negative value for " + key);
            }
            if (copy.putIfAbsent(key, value) != null) {
                throw new IllegalArgumentException("Duplicate normalized symbol: " + key);
            }
        }
        return Collections.unmodifiableMap(copy);
    }

    public static void checkCancelled() {
        if (Thread.currentThread().isInterrupted()) {
            throw new java.util.concurrent.CancellationException("Simulation interrupted");
        }
    }
}
