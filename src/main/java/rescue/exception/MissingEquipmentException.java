package rescue.exception;

import java.util.Collections;
import java.util.List;

/**
 * Thrown when a team is assigned to an incident but does not hold all the equipment the incident requires.
 *
 * @author RGU ID 2522837
 */
public class MissingEquipmentException extends RescueException {
    private static final long serialVersionUID = 1L;

    private final transient List<String> missing;

    public MissingEquipmentException(String message, List<String> missing) {
        super(message);
        this.missing = List.copyOf(missing);
    }

    /** @return the names of the equipment items the team lacks (never null) */
    public List<String> getMissing() {
        return Collections.unmodifiableList(missing);
    }
}
