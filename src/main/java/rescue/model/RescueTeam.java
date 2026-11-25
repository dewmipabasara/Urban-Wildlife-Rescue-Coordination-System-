package rescue.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import rescue.exception.InvalidTeamException;
import rescue.exception.TeamUnavailableException;

/**
 * A rescue team: its members, the animal categories it can handle, its skills and equipment,
 * and its current workload.
 *
 * <p><b>Encapsulation:</b> all state is private; collections are exposed only as unmodifiable copies.
 * <b>Thread safety:</b> the mutable state (workload and status) is guarded by the instance lock, so
 * {@link #assignIncident(String)} performs its capacity check and update atomically. This is what stops
 * two threads assigning the same single-incident team at the same time.</p>
 *
 * <p>Status rules: UNAVAILABLE is set manually and overrides everything; otherwise the team is
 * AVAILABLE with no active incidents and ASSIGNED while it holds at least one. A team that is ASSIGNED
 * can still accept more incidents until it reaches its maximum.</p>
 *
 * @author RGU ID 2522837
 */
public class RescueTeam {

    private final String teamId;
    private final List<TeamMember> members;
    private final Set<AnimalType> categories;
    private final Set<RescueSkill> skills;
    private final Set<Equipment> equipment;
    private final int maxSimultaneousIncidents;

    private final Set<String> activeIncidentIds = new LinkedHashSet<>();
    private boolean markedUnavailable;

    /**
     * @throws InvalidTeamException if the ID is blank, there are no members or categories,
     *                              or the maximum workload is below 1
     */
    public RescueTeam(String teamId, List<TeamMember> members, Set<AnimalType> categories,
                      Set<RescueSkill> skills, Set<Equipment> equipment,
                      TeamStatus initialStatus, int maxSimultaneousIncidents) throws InvalidTeamException {
        if (teamId == null || teamId.isBlank()) {
            throw new InvalidTeamException("Team ID must not be blank");
        }
        if (members == null || members.isEmpty()) {
            throw new InvalidTeamException("Team " + teamId + " must have at least one member");
        }
        if (categories == null || categories.isEmpty()) {
            throw new InvalidTeamException("Team " + teamId + " must handle at least one animal category");
        }
        if (maxSimultaneousIncidents < 1) {
            throw new InvalidTeamException("Team " + teamId + ": maximum simultaneous incidents must be at least 1");
        }
        this.teamId = teamId.trim();
        this.members = new ArrayList<>(members);
        this.categories = categories.isEmpty() ? EnumSet.noneOf(AnimalType.class) : EnumSet.copyOf(categories);
        this.skills = (skills == null || skills.isEmpty()) ? EnumSet.noneOf(RescueSkill.class) : EnumSet.copyOf(skills);
        this.equipment = equipment == null ? new LinkedHashSet<>() : new LinkedHashSet<>(equipment);
        this.maxSimultaneousIncidents = maxSimultaneousIncidents;
        this.markedUnavailable = initialStatus == TeamStatus.UNAVAILABLE;
    }

    // ------------------------------------------------------------------ capability queries

    public boolean canHandle(AnimalType type) {
        return categories.contains(type);
    }

    /** @return the required skills this team does NOT have (empty if it has them all) */
    public Set<RescueSkill> missingSkills(Set<RescueSkill> required) {
        Set<RescueSkill> missing = required.isEmpty() ? EnumSet.noneOf(RescueSkill.class) : EnumSet.copyOf(required);
        missing.removeAll(skills);
        return missing;
    }

    /** @return the required equipment this team does NOT have (empty if it has it all) */
    public Set<Equipment> missingEquipment(Set<Equipment> required) {
        Set<Equipment> missing = new LinkedHashSet<>(required);
        missing.removeAll(equipment);
        return missing;
    }

    // ------------------------------------------------------------------ workload and status (thread-safe)

    public synchronized TeamStatus getStatus() {
        if (markedUnavailable) {
            return TeamStatus.UNAVAILABLE;
        }
        return activeIncidentIds.isEmpty() ? TeamStatus.AVAILABLE : TeamStatus.ASSIGNED;
    }

    public synchronized int getWorkload() {
        return activeIncidentIds.size();
    }

    /** @return true if the team is not unavailable and has spare capacity */
    public synchronized boolean canAccept() {
        return !markedUnavailable && activeIncidentIds.size() < maxSimultaneousIncidents;
    }

    /**
     * Atomically commits this team to an incident.
     *
     * @throws TeamUnavailableException if the team is marked unavailable or is already at its maximum workload
     */
    public synchronized void assignIncident(String incidentId) throws TeamUnavailableException {
        if (markedUnavailable) {
            throw new TeamUnavailableException("Team " + teamId + " is unavailable");
        }
        if (activeIncidentIds.contains(incidentId)) {
            return; // already committed - idempotent
        }
        if (activeIncidentIds.size() >= maxSimultaneousIncidents) {
            throw new TeamUnavailableException("Team " + teamId + " is already handling its maximum of "
                    + maxSimultaneousIncidents + " incident(s)");
        }
        activeIncidentIds.add(incidentId);
    }

    /** Frees the team from an incident (completed, cancelled or unassigned). No effect if not assigned. */
    public synchronized void releaseIncident(String incidentId) {
        activeIncidentIds.remove(incidentId);
    }

    /** Manually marks the team as unavailable (e.g. off shift) or returns it to normal duty. */
    public synchronized void setUnavailable(boolean unavailable) {
        this.markedUnavailable = unavailable;
    }

    public synchronized Set<String> getActiveIncidentIds() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(activeIncidentIds));
    }

    // ------------------------------------------------------------------ getters

    public String getTeamId() {
        return teamId;
    }

    public List<TeamMember> getMembers() {
        return Collections.unmodifiableList(members);
    }

    public Set<AnimalType> getCategories() {
        return Collections.unmodifiableSet(categories);
    }

    public Set<RescueSkill> getSkills() {
        return Collections.unmodifiableSet(skills);
    }

    public Set<Equipment> getEquipment() {
        return Collections.unmodifiableSet(equipment);
    }

    public int getMaxSimultaneousIncidents() {
        return maxSimultaneousIncidents;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof RescueTeam)) {
            return false;
        }
        return teamId.equalsIgnoreCase(((RescueTeam) o).teamId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(teamId.toLowerCase());
    }

    @Override
    public String toString() {
        String names = members.stream().map(Person::getName).collect(Collectors.joining(", "));
        return teamId + " [" + getStatus() + ", load " + getWorkload() + "/" + maxSimultaneousIncidents
                + ", handles " + categories + "; members: " + names + "]";
    }
}
