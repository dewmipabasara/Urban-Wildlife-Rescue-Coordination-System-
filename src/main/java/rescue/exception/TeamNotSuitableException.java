package rescue.exception;

/**
 * Thrown when a team cannot handle the animal category or lacks a required rescue skill.
 *
 * @author RGU ID 2522837
 */
public class TeamNotSuitableException extends RescueException {
    private static final long serialVersionUID = 1L;

    public TeamNotSuitableException(String message) {
        super(message);
    }

    public TeamNotSuitableException(String message, Throwable cause) {
        super(message, cause);
    }
}
