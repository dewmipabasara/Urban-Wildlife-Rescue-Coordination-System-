package rescue.exception;

/**
 * Thrown when priority information (a label or a score) is missing, unrecognised or out of range.
 *
 * @author RGU ID 2522837
 */
public class InvalidPriorityException extends RescueException {
    private static final long serialVersionUID = 1L;

    public InvalidPriorityException(String message) {
        super(message);
    }

    public InvalidPriorityException(String message, Throwable cause) {
        super(message, cause);
    }
}
