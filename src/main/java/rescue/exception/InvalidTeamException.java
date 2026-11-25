package rescue.exception;

/**
 * Thrown when rescue-team information is incomplete, inconsistent or duplicated.
 *
 * @author RGU ID 2522837
 */
public class InvalidTeamException extends RescueException {
    private static final long serialVersionUID = 1L;

    public InvalidTeamException(String message) {
        super(message);
    }

    public InvalidTeamException(String message, Throwable cause) {
        super(message, cause);
    }
}
