package rescue.model;

import rescue.exception.InvalidInputException;

/**
 * Life-cycle states of a rescue incident.
 * <pre>
 * PENDING_ASSIGNMENT -> ASSIGNED -> IN_PROGRESS -> COMPLETED
 *        |                 |             |
 *        +-----------------+-------------+--> CANCELLED
 * ASSIGNED -> PENDING_ASSIGNMENT (team withdrawn)
 * </pre>
 *
 * @author RGU ID 2522837
 */
public enum IncidentStatus {
    PENDING_ASSIGNMENT("Pending Assignment"),
    ASSIGNED("Assigned"),
    IN_PROGRESS("In Progress"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled");

    private final String label;

    IncidentStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** @return true if moving from this state to {@code next} is allowed by the life-cycle */
    public boolean canTransitionTo(IncidentStatus next) {
        switch (this) {
            case PENDING_ASSIGNMENT:
                return next == ASSIGNED || next == CANCELLED;
            case ASSIGNED:
                return next == IN_PROGRESS || next == COMPLETED || next == PENDING_ASSIGNMENT || next == CANCELLED;
            case IN_PROGRESS:
                return next == COMPLETED || next == CANCELLED;
            default:
                return false; // COMPLETED and CANCELLED are terminal
        }
    }

    /** @return true while the incident still needs attention (not completed or cancelled) */
    public boolean isOpen() {
        return this != COMPLETED && this != CANCELLED;
    }

    /** @return true if a team is currently committed to the incident */
    public boolean holdsTeam() {
        return this == ASSIGNED || this == IN_PROGRESS;
    }

    /** @throws InvalidInputException if the text is not a known status */
    public static IncidentStatus parse(String text) throws InvalidInputException {
        if (text == null || text.isBlank()) {
            throw new InvalidInputException("Incident status is required");
        }
        String key = text.trim().toUpperCase().replace(' ', '_');
        for (IncidentStatus s : values()) {
            if (s.name().equals(key)) {
                return s;
            }
        }
        throw new InvalidInputException("Invalid incident status '" + text.trim() + "'");
    }

    @Override
    public String toString() {
        return label;
    }
}
