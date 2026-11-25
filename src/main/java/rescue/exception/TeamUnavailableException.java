package rescue.exception;

/**
 * Thrown when a team that is unavailable or at its workload limit is assigned an incident.
 *
 * @author RGU ID 2522837
 */
public class TeamUnavailableException extends RescueException {
    private static final long serialVersionUID = 1L;

    public TeamUnavailableException(String message) {
        super(message);
    }

    public TeamUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
