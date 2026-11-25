package rescue.service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import rescue.model.IncidentStatus;
import rescue.model.Priority;
import rescue.model.RescueIncident;
import rescue.model.RescueTeam;

/**
 * Builds the plain-text rescue report: a summary, then completed incidents, incidents still in progress or
 * assigned, and incidents pending assignment (most urgent first), followed by the state of every team.
 *
 * @author RGU ID 2522837
 */
public class ReportGenerator {

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final String RULE = "=".repeat(100);
    private static final String THIN = "-".repeat(100);

    /**
     * @param incidents all incidents
     * @param teams     all teams
     * @param generated the time to print in the heading
     * @return the report text
     */
    public String generate(Collection<RescueIncident> incidents, Collection<RescueTeam> teams, LocalDateTime generated) {
        List<RescueIncident> sorted = new ArrayList<>(incidents);
        sorted.sort(null); // natural order: most urgent first

        StringBuilder sb = new StringBuilder();
        sb.append(RULE).append('\n');
        sb.append("URBAN WILDLIFE RESCUE - INCIDENT REPORT\n");
        sb.append("Generated: ").append(generated.format(STAMP)).append('\n');
        sb.append(RULE).append("\n\n");

        appendSummary(sb, sorted);
        appendSection(sb, "COMPLETED INCIDENTS", filter(sorted, IncidentStatus.COMPLETED));
        List<RescueIncident> active = new ArrayList<>(filter(sorted, IncidentStatus.IN_PROGRESS));
        active.addAll(filter(sorted, IncidentStatus.ASSIGNED));
        active.sort(null);
        appendSection(sb, "ASSIGNED / IN-PROGRESS INCIDENTS", active);
        appendSection(sb, "PENDING ASSIGNMENT (most urgent first)", filter(sorted, IncidentStatus.PENDING_ASSIGNMENT));
        appendSection(sb, "CANCELLED INCIDENTS", filter(sorted, IncidentStatus.CANCELLED));
        appendTeams(sb, teams);
        return sb.toString();
    }

    private void appendSummary(StringBuilder sb, List<RescueIncident> sorted) {
        Map<IncidentStatus, Integer> byStatus = new EnumMap<>(IncidentStatus.class);
        for (IncidentStatus s : IncidentStatus.values()) {
            byStatus.put(s, 0);
        }
        Map<Priority, Integer> pendingByPriority = new EnumMap<>(Priority.class);
        for (Priority p : Priority.values()) {
            pendingByPriority.put(p, 0);
        }
        for (RescueIncident i : sorted) {
            byStatus.merge(i.getStatus(), 1, Integer::sum);
            if (i.getStatus() == IncidentStatus.PENDING_ASSIGNMENT) {
                pendingByPriority.merge(i.getPriority(), 1, Integer::sum);
            }
        }
        sb.append("SUMMARY\n").append(THIN).append('\n');
        sb.append(String.format("Total incidents          : %d%n", sorted.size()));
        for (IncidentStatus s : IncidentStatus.values()) {
            sb.append(String.format("  %-22s : %d%n", s.getLabel(), byStatus.get(s)));
        }
        sb.append("Pending by priority      : ");
        sb.append(pendingByPriority.entrySet().stream()
                .map(e -> e.getKey().getLabel() + " " + e.getValue())
                .collect(Collectors.joining(", ")));
        sb.append("\n\n");
    }

    private void appendSection(StringBuilder sb, String title, List<RescueIncident> list) {
        sb.append(title).append(" (").append(list.size()).append(")\n").append(THIN).append('\n');
        if (list.isEmpty()) {
            sb.append("  none\n\n");
            return;
        }
        sb.append(String.format("%-9s %-9s %-5s %-18s %-9s %-24s %-9s %s%n", "ID", "Priority", "Score", "Animal",
                "Condition", "Location", "Team", "Status"));
        for (RescueIncident i : list) {
            sb.append(String.format("%-9s %-9s %-5d %-18s %-9s %-24s %-9s %s%n",
                    i.getIncidentId(), i.getPriority().getLabel(), i.getPriorityScore(),
                    cut(i.getAnimal().getType().getLabel() + " x" + i.getAnimalCount(), 18),
                    i.getCondition().getLabel(), cut(i.getLocation(), 24),
                    i.getAssignedTeamId() == null ? "-" : i.getAssignedTeamId(), i.getStatus().getLabel()));
        }
        sb.append('\n');
    }

    private void appendTeams(StringBuilder sb, Collection<RescueTeam> teams) {
        sb.append("RESCUE TEAMS (").append(teams.size()).append(")\n").append(THIN).append('\n');
        List<RescueTeam> sorted = new ArrayList<>(teams);
        sorted.sort((a, b) -> a.getTeamId().compareTo(b.getTeamId()));
        for (RescueTeam t : sorted) {
            sb.append(String.format("%-8s %-12s load %d/%d  handles %s%n", t.getTeamId(), t.getStatus().getLabel(),
                    t.getWorkload(), t.getMaxSimultaneousIncidents(), t.getCategories()));
        }
        sb.append(RULE).append('\n');
    }

    private static List<RescueIncident> filter(List<RescueIncident> list, IncidentStatus status) {
        return list.stream().filter(i -> i.getStatus() == status).collect(Collectors.toList());
    }

    private static String cut(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max - 1) + "~";
    }
}
