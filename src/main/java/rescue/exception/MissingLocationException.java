package rescue.exception;

/**
 * Thrown when an incident is reported without a usable location.
 *
 * @author RGU ID 2522837
 */
public class MissingLocationException extends RescueException {
    private static final long serialVersionUID = 1L;

    public MissingLocationException(String message) {
        super(message);
    }

    public MissingLocationException(String message, Throwable cause) {
        super(message, cause);
    }
}
