package rescue.ui;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import rescue.exception.MissingEquipmentException;
import rescue.exception.RescueException;
import rescue.exception.TeamNotSuitableException;
import rescue.exception.TeamUnavailableException;
import rescue.model.AnimalType;
import rescue.model.Equipment;
import rescue.model.IncidentStatus;
import rescue.model.RescueCoordinator;
import rescue.model.RescueIncident;
import rescue.model.RescueSkill;
import rescue.model.RescueTeam;
import rescue.model.TeamMember;
import rescue.model.TeamStatus;
import rescue.model.Condition;
import rescue.service.AssignmentOutcome;
import rescue.service.IncidentManager;
import rescue.service.IncidentReport;
import rescue.service.ReportOutcome;
import rescue.service.TeamMatch;
import rescue.util.InputValidator;

/**
 * Console user interface for the rescue coordinator. All input comes from the supplied reader and all output
 * goes to the supplied stream, so the UI can be driven by scripted input in tests.
 *
 * <p>The UI contains no business rules: it collects and validates input, calls {@link IncidentManager} and
 * prints the result. Every failure from the manager is a {@link RescueException} which is shown to the user
 * as a clear message instead of a stack trace.</p>
 *
 * @author RGU ID 2522837
 */
public class ConsoleUI {

    /** Thrown internally when the input stream ends or the user types "cancel". */
    private static class UserExit extends RuntimeException {
        private static final long serialVersionUID = 1L;

        UserExit(String message) {
            super(message);
        }
    }

    private static final String LINE = "-".repeat(78);

    private final BufferedReader in;
    private final PrintStream out;
    private final IncidentManager manager;
    private final RescueCoordinator coordinator;

    public ConsoleUI(BufferedReader in, PrintStream out, IncidentManager manager, RescueCoordinator coordinator) {
        this.in = in;
        this.out = out;
        this.manager = manager;
        this.coordinator = coordinator;
    }

    /** Runs the menu loop until the user chooses Exit or the input ends. */
    public void run() {
        out.println();
        out.println("==============================================================================");
        out.println("   URBAN WILDLIFE RESCUE COORDINATION SYSTEM");
        out.println("   Signed in as: " + coordinator.getName());
        out.println("==============================================================================");
        boolean running = true;
        while (running) {
            printMenu();
            String choice;
            try {
                choice = readLine("Choose an option: ");
            } catch (UserExit e) {
                break;
            }
            try {
                running = dispatch(choice.trim());
            } catch (UserExit e) {
                if (e.getMessage().equals("input closed")) {
                    break;
                }
                out.println("  (cancelled)");
            } catch (RescueException e) {
                out.println("  ERROR: " + e.getMessage());
            }
        }
        out.println("Goodbye. All changes have already been saved to the CSV files.");
    }

    private void printMenu() {
        out.println();
        out.println(LINE);
        out.println(" MAIN MENU");
        out.println(LINE);
        out.println("  1. Report a new incident");
        out.println("  2. View incidents");
        out.println("  3. View incident details");
        out.println("  4. Register a rescue team");
        out.println("  5. View rescue teams");
        out.println("  6. Search available teams for an incident");
        out.println("  7. Assign a rescue team to an incident");
        out.println("  8. Update incident status");
        out.println("  9. Process all pending incidents (concurrent search + assign)");
        out.println(" 10. Simulate several reports arriving at once (concurrent)");
        out.println(" 11. Generate rescue report");
        out.println("  0. Exit");
        out.println(LINE);
    }

    private boolean dispatch(String choice) throws RescueException {
        switch (choice) {
            case "1":
                reportIncident();
                break;
            case "2":
                viewIncidents();
                break;
            case "3":
                viewIncidentDetails();
                break;
            case "4":
                registerTeam();
                break;
            case "5":
                viewTeams();
                break;
            case "6":
                searchTeams();
                break;
            case "7":
                assignTeam();
                break;
            case "8":
                updateStatus();
                break;
            case "9":
                processPending();
                break;
            case "10":
                simulateConcurrentReports();
                break;
            case "11":
                generateReport();
                break;
            case "0":
                return false;
            default:
                out.println("  Please enter a number from 0 to 11.");
        }
        return true;
    }

    // ================================================================== 1. report incident

    private void reportIncident() throws RescueException {
        out.println();
        out.println("REPORT A NEW INCIDENT  (type 'cancel' at any prompt to go back)");
        String type = askValid("Animal type (bird/reptile/mammal/amphibian): ", AnimalType::parse);
        String species = readLine("Species (optional, e.g. pigeon): ");
        String condition = askValid("Condition (injured/trapped/displaced/abandoned): ", Condition::parse);
        String location = askValid("Approximate location: ", InputValidator::requireLocation);
        String count = askValid("Number of animals: ",
                v -> InputValidator.parsePositiveInt(v, "Number of animals", InputValidator.MAX_ANIMALS));
        String danger = askValid("Immediate danger? (yes/no): ", v -> InputValidator.parseYesNo(v, "Immediate danger"));
        String special = askValid("Special requirements, comma separated (e.g. Ladder, Animal carrier; blank for none): ",
                InputValidator::parseEquipmentList);
        String name = askValid("Reporter name: ", v -> InputValidator.requireText(v, "Reporter name"));
        String contact = askValid("Reporter contact (phone or e-mail): ", InputValidator::requireContact);
        String staff = askValid("Are you organisation staff? (yes/no): ", v -> InputValidator.parseYesNo(v, "Staff"));

        RescueIncident incident = manager.reportIncident(new IncidentReport(type, species, condition, location, count,
                danger, special, name, contact, InputValidator.parseYesNo(staff, "Staff")));
        out.println();
        out.println("  Incident recorded.");
        out.println("  ID       : " + incident.getIncidentId());
        out.println("  Priority : " + incident.getPriority() + " (score " + incident.getPriorityScore() + "/100)");
        out.println("  Status   : " + incident.getStatus());

        List<TeamMatch> matches = manager.findSuitableTeams(incident.getIncidentId());
        printMatches(matches);
        if (!matches.isEmpty() && confirm("Assign the best match (" + matches.get(0).getTeam().getTeamId() + ") now? (yes/no): ")) {
            manager.assignTeam(incident.getIncidentId(), matches.get(0).getTeam().getTeamId(), coordinator);
            out.println("  Team " + matches.get(0).getTeam().getTeamId() + " assigned to " + incident.getIncidentId() + ".");
        } else if (matches.isEmpty()) {
            out.println("  The incident will stay in Pending Assignment until a suitable team is free.");
        }
    }

    // ================================================================== 2/3. view

    private void viewIncidents() {
        out.println();
        out.println("VIEW INCIDENTS: 1) All  2) Pending assignment  3) Assigned/In progress  4) Completed  5) Cancelled");
        String choice = readLine("Choose filter [1]: ").trim();
        List<RescueIncident> list = manager.getAllIncidents();
        IncidentStatus filter = null;
        switch (choice) {
            case "2":
                filter = IncidentStatus.PENDING_ASSIGNMENT;
                break;
            case "4":
                filter = IncidentStatus.COMPLETED;
                break;
            case "5":
                filter = IncidentStatus.CANCELLED;
                break;
            default:
                break;
        }
        final IncidentStatus wanted = filter;
        final boolean active = choice.equals("3");
        list = list.stream()
                .filter(i -> wanted == null || i.getStatus() == wanted)
                .filter(i -> !active || i.getStatus().holdsTeam())
                .collect(Collectors.toList());
        printIncidentTable(list);
    }

    private void printIncidentTable(List<RescueIncident> list) {
        if (list.isEmpty()) {
            out.println("  No incidents to show.");
            return;
        }
        out.println(String.format("%-9s %-9s %-5s %-22s %-9s %-26s %-18s %s", "ID", "Priority", "Score", "Animal",
                "Condition", "Location", "Status", "Team"));
        out.println(LINE + "-".repeat(30));
        for (RescueIncident i : list) {
            out.println(String.format("%-9s %-9s %-5d %-22s %-9s %-26s %-18s %s", i.getIncidentId(), i.getPriority(),
                    i.getPriorityScore(), cut(i.getAnimal().getType() + " x" + i.getAnimalCount(), 22), i.getCondition(),
                    cut(i.getLocation(), 26), i.getStatus(), i.getAssignedTeamId() == null ? "-" : i.getAssignedTeamId()));
        }
        out.println(list.size() + " incident(s).");
    }

    private void viewIncidentDetails() throws RescueException {
        RescueIncident i = manager.getIncident(readLine("Incident ID: "));
        out.println();
        out.println("INCIDENT " + i.getIncidentId());
        out.println(LINE);
        out.println("  Animal            : " + i.getAnimal() + " x" + i.getAnimalCount());
        out.println("  Condition         : " + i.getCondition());
        out.println("  Location          : " + i.getLocation());
        out.println("  Immediate danger  : " + (i.isImmediateDanger() ? "Yes" : "No"));
        out.println("  Special needs     : " + (i.getSpecialRequirements().isEmpty() ? "none" : i.getSpecialRequirements()));
        out.println("  Required equipment: " + i.getRequiredEquipment());
        out.println("  Required skills   : " + (i.getRequiredSkills().isEmpty() ? "none" : i.getRequiredSkills()));
        out.println("  Reporter          : " + i.getReporter() + ", " + i.getReporter().getContact());
        out.println("  Reported at       : " + i.getReportedAt());
        out.println("  Priority          : " + i.getPriority() + " (score " + i.getPriorityScore() + "/100)");
        out.println("  Status            : " + i.getStatus());
        out.println("  Assigned team     : " + (i.getAssignedTeamId() == null ? "-" : i.getAssignedTeamId()
                + " (by " + i.getAssignedBy() + ")"));
        if (i.getCompletedAt() != null) {
            out.println("  Completed at      : " + i.getCompletedAt());
        }
    }

    // ================================================================== 4/5. teams

    private void registerTeam() throws RescueException {
        out.println();
        out.println("REGISTER A RESCUE TEAM  (type 'cancel' to go back)");
        String id = askValid("Team ID (e.g. T07): ", v -> InputValidator.requireText(v, "Team ID"));
        String membersText = askValid("Members as Name:Role, comma separated (e.g. Ann Lee:Leader, Bo Chan:Handler): ",
                v -> parseMembers(v));
        String catText = askValid("Animal categories handled (comma separated): ", v -> parseCategories(v));
        String skillText = askValid("Rescue skills (comma separated; options: " + EnumSet.allOf(RescueSkill.class) + "): ",
                v -> parseSkills(v));
        String equipText = askValid("Equipment (comma separated): ", InputValidator::parseEquipmentList);
        String maxText = askValid("Maximum simultaneous incidents: ",
                v -> InputValidator.parsePositiveInt(v, "Maximum incidents", 20));
        RescueTeam team = new RescueTeam(id, parseMembers(membersText), parseCategories(catText), parseSkills(skillText),
                InputValidator.parseEquipmentList(equipText), TeamStatus.AVAILABLE, Integer.parseInt(maxText.trim()));
        manager.registerTeam(team);
        out.println("  Team " + team.getTeamId() + " registered and saved.");
    }

    private static List<TeamMember> parseMembers(String text) throws RescueException {
        List<TeamMember> members = new ArrayList<>();
        for (String part : text.split(",")) {
            if (!part.isBlank()) {
                String[] p = part.split(":", 2);
                members.add(new TeamMember(p[0], p.length > 1 ? p[1] : null));
            }
        }
        if (members.isEmpty()) {
            throw new rescue.exception.InvalidTeamException("A team needs at least one member");
        }
        return members;
    }

    private static Set<AnimalType> parseCategories(String text) throws RescueException {
        Set<AnimalType> set = EnumSet.noneOf(AnimalType.class);
        for (String part : text.split(",")) {
            if (!part.isBlank()) {
                set.add(AnimalType.parse(part));
            }
        }
        if (set.isEmpty()) {
            throw new rescue.exception.InvalidTeamException("A team must handle at least one animal category");
        }
        return set;
    }

    private static Set<RescueSkill> parseSkills(String text) throws RescueException {
        Set<RescueSkill> set = EnumSet.noneOf(RescueSkill.class);
        for (String part : text.split(",")) {
            if (!part.isBlank()) {
                set.add(RescueSkill.parse(part));
            }
        }
        return set;
    }

    private void viewTeams() {
        out.println();
        out.println(String.format("%-6s %-12s %-6s %-26s %s", "Team", "Status", "Load", "Handles", "Members"));
        out.println(LINE + "-".repeat(20));
        for (RescueTeam t : manager.getAllTeams()) {
            out.println(String.format("%-6s %-12s %-6s %-26s %s", t.getTeamId(), t.getStatus(),
                    t.getWorkload() + "/" + t.getMaxSimultaneousIncidents(), t.getCategories(),
                    t.getMembers().stream().map(TeamMember::getName).collect(Collectors.joining(", "))));
        }
    }

    // ================================================================== 6/7. search and assign

    private void searchTeams() throws RescueException {
        RescueIncident incident = manager.getIncident(readLine("Incident ID: "));
        out.println("  " + incident);
        printMatches(manager.findSuitableTeams(incident.getIncidentId()));
        out.println("  Teams that are not suitable:");
        boolean any = false;
        for (RescueTeam t : manager.getAllTeams()) {
            List<String> reasons = manager.explainUnsuitable(incident.getIncidentId(), t.getTeamId());
            if (!reasons.isEmpty()) {
                any = true;
                out.println("    " + t.getTeamId() + ": " + String.join("; ", reasons));
            }
        }
        if (!any) {
            out.println("    (none - every team is suitable)");
        }
    }

    private void assignTeam() throws RescueException {
        String incidentId = readLine("Incident ID: ");
        RescueIncident incident = manager.getIncident(incidentId);
        printMatches(manager.findSuitableTeams(incident.getIncidentId()));
        String teamId = readLine("Team ID to assign: ");
        try {
            manager.assignTeam(incident.getIncidentId(), teamId, coordinator);
            out.println("  Team " + teamId.trim().toUpperCase() + " assigned to " + incident.getIncidentId()
                    + ". Status is now " + incident.getStatus() + ".");
        } catch (TeamUnavailableException e) {
            out.println("  CANNOT ASSIGN (team unavailable): " + e.getMessage());
        } catch (MissingEquipmentException e) {
            out.println("  CANNOT ASSIGN (missing equipment): " + e.getMessage());
        } catch (TeamNotSuitableException e) {
            out.println("  CANNOT ASSIGN (team not suitable): " + e.getMessage());
        }
    }

    private void printMatches(List<TeamMatch> matches) {
        if (matches.isEmpty()) {
            out.println("  No suitable team is currently available.");
            return;
        }
        out.println("  Suitable teams (best first):");
        int rank = 1;
        for (TeamMatch m : matches) {
            RescueTeam t = m.getTeam();
            out.println(String.format("    %d. %-5s score %5.1f  load %d/%d  members: %s", rank++, t.getTeamId(),
                    m.getScore(), t.getWorkload(), t.getMaxSimultaneousIncidents(),
                    t.getMembers().stream().map(TeamMember::getName).collect(Collectors.joining(", "))));
        }
    }

    // ================================================================== 8. update status

    private void updateStatus() throws RescueException {
        RescueIncident incident = manager.getIncident(readLine("Incident ID: "));
        out.println("  Current status: " + incident.getStatus());
        out.println("  New status: 1) In Progress  2) Completed  3) Cancelled  4) Return to Pending Assignment");
        IncidentStatus next;
        switch (readLine("Choose: ").trim()) {
            case "1":
                next = IncidentStatus.IN_PROGRESS;
                break;
            case "2":
                next = IncidentStatus.COMPLETED;
                break;
            case "3":
                next = IncidentStatus.CANCELLED;
                break;
            case "4":
                next = IncidentStatus.PENDING_ASSIGNMENT;
                break;
            default:
                out.println("  Not a valid choice.");
                return;
        }
        manager.updateStatus(incident.getIncidentId(), next);
        out.println("  " + incident.getIncidentId() + " is now " + incident.getStatus() + ".");
    }

    // ================================================================== 9. process pending / 10. simulate

    private void processPending() throws RescueException {
        List<RescueIncident> pending = manager.getPendingIncidents();
        if (pending.isEmpty()) {
            out.println("  There are no incidents pending assignment.");
            return;
        }
        out.println("  Searching teams for " + pending.size() + " pending incident(s) concurrently...");
        Map<String, List<TeamMatch>> found = manager.searchPendingConcurrently();
        for (Map.Entry<String, List<TeamMatch>> e : found.entrySet()) {
            RescueIncident i = manager.getIncident(e.getKey());
            out.println("  " + i.getIncidentId() + " [" + i.getPriority() + "] -> "
                    + (e.getValue().isEmpty() ? "no suitable team" : e.getValue().stream().map(TeamMatch::toString)
                    .collect(Collectors.joining(", "))));
        }
        if (confirm("Assign the best available team to each, most urgent first? (yes/no): ")) {
            for (AssignmentOutcome o : manager.autoAssignPending(coordinator)) {
                out.println("  " + o.incidentId() + ": " + o.message());
            }
        }
    }

    private void simulateConcurrentReports() throws RescueException {
        String text = readLine("How many valid reports to submit at once [10]: ").trim();
        int n = text.isEmpty() ? 10 : InputValidator.parsePositiveInt(text, "Count", 100);
        List<IncidentReport> reports = SampleReports.build(n, true);
        out.println("  Submitting " + reports.size() + " reports (2 are deliberately invalid) on 4 worker threads...");
        long start = System.nanoTime();
        List<ReportOutcome> outcomes = manager.reportConcurrently(reports, 4);
        long ms = (System.nanoTime() - start) / 1_000_000;
        for (ReportOutcome o : outcomes) {
            out.println(String.format("  #%-2d %-22s %s", o.index() + 1, "[" + o.threadName() + "]",
                    o.isSuccess() ? o.incident().getIncidentId() + " " + o.incident().getPriority() + " (" + o.incident().getPriorityScore() + ")"
                            : "REJECTED: " + o.error()));
        }
        long ok = outcomes.stream().filter(ReportOutcome::isSuccess).count();
        out.println("  " + ok + " accepted, " + (outcomes.size() - ok) + " rejected, finished in " + ms + " ms. Saved.");
    }

    // ================================================================== 11. report

    private void generateReport() throws RescueException {
        Path file = manager.generateReport();
        out.println(manager.buildReportText());
        out.println("  Report saved to " + file.toAbsolutePath());
    }

    // ================================================================== input helpers

    /** Functional interface for a validator that may throw a checked exception. */
    private interface Check {
        Object validate(String value) throws RescueException;
    }

    /**
     * Prompts until the validator accepts the answer. The raw text is returned (the manager validates again).
     * Typing "cancel" abandons the current operation.
     */
    private String askValid(String prompt, Check check) {
        while (true) {
            String answer = readLine(prompt);
            try {
                check.validate(answer);
                return answer.trim();
            } catch (RescueException e) {
                out.println("  Invalid: " + e.getMessage());
            }
        }
    }

    private boolean confirm(String prompt) {
        while (true) {
            String a = readLine(prompt).trim().toLowerCase();
            if (a.equals("y") || a.equals("yes")) {
                return true;
            }
            if (a.equals("n") || a.equals("no")) {
                return false;
            }
            out.println("  Please answer yes or no.");
        }
    }

    private String readLine(String prompt) {
        out.print(prompt);
        out.flush();
        try {
            String line = in.readLine();
            if (line == null) {
                throw new UserExit("input closed");
            }
            if (line.trim().equalsIgnoreCase("cancel")) {
                throw new UserExit("cancelled");
            }
            return line;
        } catch (IOException e) {
            throw new UserExit("input closed");
        }
    }

    private static String cut(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max - 1) + "~";
    }
}
