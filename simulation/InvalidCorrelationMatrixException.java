package simulation;

public final class InvalidCorrelationMatrixException extends IllegalArgumentException {
    private static final long serialVersionUID = 1L;

    public InvalidCorrelationMatrixException(String message) {
        super(message);
    }
}
