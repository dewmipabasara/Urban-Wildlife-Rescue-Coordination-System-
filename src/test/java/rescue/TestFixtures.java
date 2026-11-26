package rescue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import rescue.exception.RescueException;
import rescue.io.FileManager;
import rescue.model.AnimalType;
import rescue.model.RescueSkill;
import rescue.model.RescueTeam;
import rescue.model.TeamMember;
import rescue.model.TeamStatus;
import rescue.model.Equipment;
import rescue.service.IncidentManager;
import rescue.service.IncidentReport;
import rescue.util.InputValidator;

/**
 * Shared helpers for the tests (RGU ID 2522837).
 */
public final class TestFixtures {

    private TestFixtures() {
    }

    /** Copies the real sample CSV files into a temporary folder so tests never touch the project data. */
    public static Path copySampleData(Path into) throws IOException {
        Path data = Files.createDirectories(into.resolve("data"));
        for (String f : List.of("incidents.csv", "teams.csv")) {
            Files.copy(Paths.get("data", f), data.resolve(f), StandardCopyOption.REPLACE_EXISTING);
        }
        return data;
    }

    public static IncidentManager loadedManager(Path root) throws IOException, RescueException {
        Path data = copySampleData(root);
        IncidentManager m = new IncidentManager(new FileManager(data, root.resolve("reports")));
        m.loadData();
        return m;
    }

    /** A manager with the given teams and no incidents (files written into root/data). */
    public static IncidentManager emptyManager(Path root, RescueTeam... teams) throws IOException, RescueException {
        Path data = Files.createDirectories(root.resolve("data"));
        Files.writeString(data.resolve("teams.csv"), "teamId,members,animalCategories,skills,equipment,status,maxIncidents\n");
        Files.writeString(data.resolve("incidents.csv"),
                "incidentId,reportedAt,animalType,species,condition,location,animalCount,immediateDanger,"
                        + "specialRequirements,reporterName,reporterContact,priorityScore,priority,status,"
                        + "assignedTeamId,assignedBy,completedAt\n");
        IncidentManager m = new IncidentManager(new FileManager(data, root.resolve("reports")));
        m.loadData();
        for (RescueTeam t : teams) {
            m.registerTeam(t);
        }
        return m;
    }

    public static RescueTeam team(String id, int max, AnimalType type, String... equipment) throws RescueException {
        Set<Equipment> eq = new java.util.LinkedHashSet<>();
        for (String e : equipment) {
            eq.add(Equipment.of(e));
        }
        return new RescueTeam(id, List.of(new TeamMember("Member of " + id, "Leader")), EnumSet.of(type),
                EnumSet.allOf(RescueSkill.class), eq, TeamStatus.AVAILABLE, max);
    }

    public static IncidentReport report(String type, String condition, String location, String count,
                                        String danger, String special) {
        return new IncidentReport(type, "", condition, location, count, danger, special, "Test Reporter",
                "07700 900000", false);
    }

    public static IncidentReport birdReport() {
        return report("bird", "injured", "Hazlehead Park, Aberdeen", "1", "no", "");
    }

    static {
        // keep the log quiet and out of the project folder while tests run
        rescue.util.AppLogger.configure(Paths.get(System.getProperty("java.io.tmpdir"), "rescue-test-logs"));
        InputValidator.class.getName();
    }
}
