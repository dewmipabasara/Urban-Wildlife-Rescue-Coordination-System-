package rescue.model;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

import rescue.exception.InvalidInputException;
import rescue.exception.InvalidPriorityException;
import rescue.exception.InvalidStatusTransitionException;
import rescue.exception.MissingLocationException;

/**
 * A reported wildlife incident. Immutable report data (animal, condition, location, count, danger,
 * reporter) is fixed at construction; the mutable parts (priority, status, assigned team) can only be
 * changed through methods that enforce the incident rules.
 *
 * <p>Instances are shared between threads, so every method that reads or writes mutable state is
 * {@code synchronized}. Incidents sort by urgency: priority category first, then higher score, then
 * earlier report time, then ID.</p>
 *
 * @author RGU ID 2522837
 */
public class RescueIncident implements Comparable<RescueIncident> {

    private final String incidentId;
    private final Animal animal;
    private final Condition condition;
    private final String location;
    private final int animalCount;
    private final boolean immediateDanger;
    private final Set<Equipment> specialRequirements;
    private final Reporter reporter;
    private final LocalDateTime reportedAt;

    private int priorityScore;
    private Priority priority = Priority.LOW;
    private boolean assessed;
    private IncidentStatus status = IncidentStatus.PENDING_ASSIGNMENT;
    private String assignedTeamId;
    private String assignedBy;
    private LocalDateTime completedAt;

    /**
     * @throws InvalidInputException    if the ID is blank, the count is below 1, or animal/condition/reporter is null
     * @throws MissingLocationException if the location is blank
     */
    public RescueIncident(String incidentId, Animal animal, Condition condition, String location,
                          int animalCount, boolean immediateDanger, Set<Equipment> specialRequirements,
                          Reporter reporter, LocalDateTime reportedAt)
            throws InvalidInputException, MissingLocationException {
        if (incidentId == null || incidentId.isBlank()) {
            throw new InvalidInputException("Incident ID must not be blank");
        }
        if (animal == null || condition == null || reporter == null) {
            throw new InvalidInputException("Animal, condition and reporter are required");
        }
        if (location == null || location.isBlank()) {
            throw new MissingLocationException("A location is required for incident " + incidentId);
        }
        if (animalCount < 1) {
            throw new InvalidInputException("Number of animals must be at least 1 (was " + animalCount + ")");
        }
        this.incidentId = incidentId.trim();
        this.animal = animal;
        this.condition = condition;
        this.location = location.trim();
        this.animalCount = animalCount;
        this.immediateDanger = immediateDanger;
        this.specialRequirements = specialRequirements == null
                ? new LinkedHashSet<>() : new LinkedHashSet<>(specialRequirements);
        this.reporter = reporter;
        this.reportedAt = (reportedAt == null ? LocalDateTime.now() : reportedAt).truncatedTo(ChronoUnit.SECONDS);
    }

    // ------------------------------------------------------------------ requirements derived from the report

    /** @return equipment the reporter asked for plus the animal's standard equipment */
    public Set<Equipment> getRequiredEquipment() {
        Set<Equipment> all = new LinkedHashSet<>(specialRequirements);
        all.addAll(animal.standardEquipment());
        return Collections.unmodifiableSet(all);
    }

    /** @return skills implied by the animal, its condition and the equipment needed */
    public Set<RescueSkill> getRequiredSkills() {
        Set<RescueSkill> skills = EnumSet.noneOf(RescueSkill.class);
        skills.addAll(animal.baseRequiredSkills());
        if (condition.getRequiredSkill() != null) {
            skills.add(condition.getRequiredSkill());
        }
        for (Equipment e : getRequiredEquipment()) {
            if (e.impliedSkill() != null) {
                skills.add(e.impliedSkill());
            }
        }
        return skills;
    }

    // ------------------------------------------------------------------ priority

    /**
     * Records a freshly calculated priority.
     *
     * @throws InvalidPriorityException if the score is outside 0-100
     */
    public synchronized void applyPriority(int score) throws InvalidPriorityException {
        this.priority = Priority.fromScore(score);
        this.priorityScore = score;
        this.assessed = true;
    }

    /**
     * Restores a stored priority (used when loading from file).
     *
     * @throws InvalidPriorityException if the score is outside 0-100
     */
    public synchronized void restorePriority(int score, Priority storedPriority) throws InvalidPriorityException {
        if (score < 0 || score > Priority.MAX_SCORE) {
            throw new InvalidPriorityException("Priority score " + score + " is outside the range 0-" + Priority.MAX_SCORE);
        }
        if (storedPriority == null) {
            throw new InvalidPriorityException("Priority is required");
        }
        this.priorityScore = score;
        this.priority = storedPriority;
        this.assessed = true;
    }

    // ------------------------------------------------------------------ status / assignment

    /**
     * Assigns a team: PENDING_ASSIGNMENT to ASSIGNED.
     *
     * @throws InvalidStatusTransitionException if the incident is not awaiting assignment
     */
    public synchronized void assignTo(String teamId, String coordinatorName) throws InvalidStatusTransitionException {
        if (!status.canTransitionTo(IncidentStatus.ASSIGNED)) {
            throw new InvalidStatusTransitionException(status.getLabel(), IncidentStatus.ASSIGNED.getLabel());
        }
        this.status = IncidentStatus.ASSIGNED;
        this.assignedTeamId = teamId;
        this.assignedBy = coordinatorName;
    }

    /**
     * Moves the incident to a new status if the life-cycle allows it. Returning to
     * PENDING_ASSIGNMENT clears the team; COMPLETED records the completion time.
     * (ASSIGNED can only be entered through {@link #assignTo}, which records the team.)
     *
     * @throws InvalidStatusTransitionException if the change is not allowed
     */
    public synchronized void changeStatus(IncidentStatus next) throws InvalidStatusTransitionException {
        if (next == IncidentStatus.ASSIGNED || !status.canTransitionTo(next)) {
            throw new InvalidStatusTransitionException(status.getLabel(), next.getLabel());
        }
        this.status = next;
        if (next == IncidentStatus.PENDING_ASSIGNMENT) {
            this.assignedTeamId = null;
            this.assignedBy = null;
        } else if (next == IncidentStatus.COMPLETED) {
            this.completedAt = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);
        }
    }

    /** Restores stored state without checking transitions (used when loading from file). */
    public synchronized void restoreState(IncidentStatus storedStatus, String teamId, String coordinator,
                                          LocalDateTime completed) {
        this.status = storedStatus;
        this.assignedTeamId = (teamId == null || teamId.isBlank()) ? null : teamId.trim();
        this.assignedBy = (coordinator == null || coordinator.isBlank()) ? null : coordinator.trim();
        this.completedAt = completed;
    }

    // ------------------------------------------------------------------ getters

    public String getIncidentId() {
        return incidentId;
    }

    public Animal getAnimal() {
        return animal;
    }

    public Condition getCondition() {
        return condition;
    }

    public String getLocation() {
        return location;
    }

    public int getAnimalCount() {
        return animalCount;
    }

    public boolean isImmediateDanger() {
        return immediateDanger;
    }

    public Set<Equipment> getSpecialRequirements() {
        return Collections.unmodifiableSet(specialRequirements);
    }

    public Reporter getReporter() {
        return reporter;
    }

    public LocalDateTime getReportedAt() {
        return reportedAt;
    }

    public synchronized int getPriorityScore() {
        return priorityScore;
    }

    public synchronized Priority getPriority() {
        return priority;
    }

    public synchronized boolean isAssessed() {
        return assessed;
    }

    public synchronized IncidentStatus getStatus() {
        return status;
    }

    public synchronized String getAssignedTeamId() {
        return assignedTeamId;
    }

    public synchronized String getAssignedBy() {
        return assignedBy;
    }

    public synchronized LocalDateTime getCompletedAt() {
        return completedAt;
    }

    // ------------------------------------------------------------------ ordering / identity

    /** Most urgent first: category, then higher score, then earlier report, then ID. */
    @Override
    public int compareTo(RescueIncident other) {
        int byPriority = Integer.compare(getPriority().ordinal(), other.getPriority().ordinal());
        if (byPriority != 0) {
            return byPriority;
        }
        int byScore = Integer.compare(other.getPriorityScore(), getPriorityScore());
        if (byScore != 0) {
            return byScore;
        }
        int byTime = reportedAt.compareTo(other.reportedAt);
        return byTime != 0 ? byTime : incidentId.compareTo(other.incidentId);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof RescueIncident)) {
            return false;
        }
        return incidentId.equals(((RescueIncident) o).incidentId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(incidentId);
    }

    @Override
    public synchronized String toString() {
        return incidentId + " | " + priority + " (" + priorityScore + ") | " + animal + " x" + animalCount
                + " | " + condition + " | " + location + " | " + status;
    }
}
