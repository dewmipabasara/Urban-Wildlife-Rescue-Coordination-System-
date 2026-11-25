package rescue.exception;

/**
 * Thrown when no rescue team exists for the requested ID.
 *
 * @author RGU ID 2522837
 */
public class TeamNotFoundException extends RescueException {
    private static final long serialVersionUID = 1L;

    public TeamNotFoundException(String message) {
        super(message);
    }

    public TeamNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}
