package rescue.exception;

/**
 * Thrown when no incident exists for the requested ID.
 *
 * @author RGU ID 2522837
 */
public class IncidentNotFoundException extends RescueException {
    private static final long serialVersionUID = 1L;

    public IncidentNotFoundException(String message) {
        super(message);
    }

    public IncidentNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}
