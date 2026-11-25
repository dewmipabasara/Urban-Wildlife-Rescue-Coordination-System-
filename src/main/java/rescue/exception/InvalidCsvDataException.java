package rescue.exception;

/**
 * Thrown when a CSV file (or one of its rows) is malformed: wrong header, wrong column count,
 * unterminated quotes or values that cannot be converted to the expected type.
 *
 * @author RGU ID 2522837
 */
public class InvalidCsvDataException extends RescueException {
    private static final long serialVersionUID = 1L;

    private final int lineNumber;

    public InvalidCsvDataException(String message, int lineNumber) {
        super(lineNumber > 0 ? "Line " + lineNumber + ": " + message : message);
        this.lineNumber = lineNumber;
    }

    public InvalidCsvDataException(String message, int lineNumber, Throwable cause) {
        super(lineNumber > 0 ? "Line " + lineNumber + ": " + message : message, cause);
        this.lineNumber = lineNumber;
    }

    /** @return the 1-based line number the problem was found on, or 0 if not line-specific */
    public int getLineNumber() {
        return lineNumber;
    }
}
