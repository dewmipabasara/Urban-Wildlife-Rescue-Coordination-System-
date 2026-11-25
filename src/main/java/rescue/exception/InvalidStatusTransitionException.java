package rescue.exception;

/**
 * Thrown when an incident status change is not permitted by the incident life-cycle
 * (for example, re-opening a completed incident).
 *
 * @author RGU ID 2522837
 */
public class InvalidStatusTransitionException extends RescueException {
    private static final long serialVersionUID = 1L;

    public InvalidStatusTransitionException(String from, String to) {
        super("Cannot change incident status from " + from + " to " + to);
    }
}
