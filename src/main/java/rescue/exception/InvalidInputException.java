package rescue.exception;

/**
 * Thrown when user-supplied data fails validation (blank text, bad number, bad contact details).
 *
 * @author RGU ID 2522837
 */
public class InvalidInputException extends RescueException {
    private static final long serialVersionUID = 1L;

    public InvalidInputException(String message) {
        super(message);
    }

    public InvalidInputException(String message, Throwable cause) {
        super(message, cause);
    }
}
