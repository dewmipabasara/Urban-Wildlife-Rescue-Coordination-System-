package rescue.model;

import rescue.exception.InvalidTeamException;

/**
 * Current status of a rescue team.
 *
 * @author RGU ID 2522837
 */
public enum TeamStatus {
    AVAILABLE("Available"),
    ASSIGNED("Assigned"),
    UNAVAILABLE("Unavailable");

    private final String label;

    TeamStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** @throws InvalidTeamException if the text is not a known team status */
    public static TeamStatus parse(String text) throws InvalidTeamException {
        if (text == null || text.isBlank()) {
            throw new InvalidTeamException("Team status is required (available, assigned or unavailable)");
        }
        String key = text.trim().toUpperCase();
        for (TeamStatus s : values()) {
            if (s.name().equals(key)) {
                return s;
            }
        }
        throw new InvalidTeamException("Invalid team status '" + text.trim() + "'");
    }

    @Override
    public String toString() {
        return label;
    }
}
