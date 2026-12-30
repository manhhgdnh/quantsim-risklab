package simulation;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import util.Checks;

/** Validates an SPD correlation matrix and factors it once as R = L L^T. */
public final class CorrelationEngine {
    private static final double TOL = 1e-12;
    private final List<String> symbols;
    private final double[][] matrix, lower;

    public CorrelationEngine(List<String> symbols, double[][] input) {
        this.symbols = List.copyOf(symbols).stream().map(Checks::symbol).toList();
        int d = symbols.size();
        Objects.requireNonNull(input, "correlation");
        if (d == 0 || input.length != d || new HashSet<>(this.symbols).size() != d) {
            throw new InvalidCorrelationMatrixException("Invalid matrix dimension or asset order");
        }
        for (double[] row : input) {
            if (row == null || row.length != d) {
                throw new InvalidCorrelationMatrixException("Matrix must be square");
            }
            for (double x : row) {
                if (!Double.isFinite(x) || x < -1 || x > 1) {
                    throw new InvalidCorrelationMatrixException("Correlation must be finite in [-1, 1]");
                }
            }
        }
        matrix = new double[d][d];
        lower = new double[d][d];
        for (int i = 0; i < d; i++) {
            if (Math.abs(input[i][i] - 1) > TOL) {
                throw new InvalidCorrelationMatrixException("Diagonal must equal 1");
            }
            matrix[i][i] = 1;
            for (int j = 0; j < i; j++) {
                if (Math.abs(input[i][j] - input[j][i]) > TOL) {
                    throw new InvalidCorrelationMatrixException("Matrix is not symmetric");
                }
                // Canonicalize only discrepancies within the declared rounding tolerance.
                matrix[i][j] = matrix[j][i] = 0.5 * input[i][j] + 0.5 * input[j][i];
            }
        }
        for (int i = 0; i < d; i++) {
            for (int j = 0; j <= i; j++) {
                double sum = matrix[i][j];
                for (int k = 0; k < j; k++) sum -= lower[i][k] * lower[j][k];
                if (i == j) {
                    if (sum <= TOL) {
                        throw new InvalidCorrelationMatrixException(
                                "Matrix is singular, nearly singular or not positive definite");
                    }
                    lower[i][j] = Math.sqrt(sum);
                } else {
                    lower[i][j] = sum / lower[j][j];
                }
            }
        }
    }

    public List<String> getSymbols() { return symbols; }
    public double[][] getMatrix() { return copy(matrix); }
    public double[][] getLowerFactor() { return copy(lower); }

    /** Returns L*z through out. Arrays must be distinct. */
    public void transform(double[] z, double[] out) {
        if (z.length != symbols.size() || out.length != z.length || z == out) {
            throw new IllegalArgumentException("Invalid Gaussian vector or aliased output");
        }
        for (int i = 0; i < z.length; i++) {
            double sum = 0;
            for (int j = 0; j <= i; j++) sum += lower[i][j] * z[j];
            out[i] = Checks.result(sum, "correlated Gaussian");
        }
    }

    private static double[][] copy(double[][] source) {
        double[][] result = new double[source.length][];
        for (int i = 0; i < source.length; i++) result[i] = source[i].clone();
        return result;
    }
}
