package rescue.service;

/**
 * Result of trying to assign a team to one incident during automatic assignment.
 *
 * @param incidentId the incident
 * @param teamId     the team assigned, or null if the incident stays pending
 * @param message    human-readable explanation
 * @author RGU ID 2522837
 */
public record AssignmentOutcome(String incidentId, String teamId, String message) {

    public boolean isAssigned() {
        return teamId != null;
    }
}
