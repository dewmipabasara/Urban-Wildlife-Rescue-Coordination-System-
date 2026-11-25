package rescue.exception;

/**
 * Root of the application's checked exception hierarchy.
 * Every business-rule or data failure in the system is reported as a subclass of this type,
 * so callers can either handle a specific failure or catch all of them with one clause.
 *
 * @author RGU ID 2522837
 */
public class RescueException extends Exception {
    private static final long serialVersionUID = 1L;

    public RescueException(String message) {
        super(message);
    }

    public RescueException(String message, Throwable cause) {
        super(message, cause);
    }
}
