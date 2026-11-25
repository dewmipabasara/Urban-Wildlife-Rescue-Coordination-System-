package rescue.exception;

/**
 * Thrown when an incident ID already exists in the system.
 *
 * @author RGU ID 2522837
 */
public class DuplicateIncidentException extends RescueException {
    private static final long serialVersionUID = 1L;

    public DuplicateIncidentException(String message) {
        super(message);
    }

    public DuplicateIncidentException(String message, Throwable cause) {
        super(message, cause);
    }
}
