package rescue;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import rescue.exception.FileOperationException;
import rescue.exception.InvalidCsvDataException;
import rescue.io.FileManager;
import rescue.io.LoadResult;
import rescue.model.IncidentStatus;
import rescue.model.RescueCoordinator;
import rescue.model.RescueIncident;
import rescue.model.RescueTeam;
import rescue.service.IncidentManager;
import rescue.service.LoadSummary;

/** File-handling, CSV validation and file-integrity tests (RGU ID 2522837). */
public class FileHandlingTest {

    private static final String INCIDENT_HEADER = 
            "incidentId,reportedAt,animalType,species,condition,location,animalCount,immediateDanger,"
                    + "specialRequirements,reporterName,reporterContact,priorityScore,priority,status,"
                    + "assignedTeamId,assignedBy,completedAt";

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private FileManager fm(Path data) {
        return new FileManager(data, tmp.getRoot().toPath().resolve("reports"));
    }

    @Test
    public void sampleDataLoadsWithoutProblems() throws Exception {
        Path data = TestFixtures.copySampleData(tmp.getRoot().toPath());
        LoadResult<RescueIncident> inc = fm(data).loadIncidents();
        LoadResult<RescueTeam> teams = fm(data).loadTeams();
        assertEquals(13, inc.getItems().size());
        assertEquals(6, teams.getItems().size());
        assertFalse(inc.hasErrors());
        assertFalse(teams.hasErrors());
    }

    @Test
    public void saveThenLoadPreservesEveryField() throws Exception {
        Path root = tmp.getRoot().toPath();
        IncidentManager m = TestFixtures.loadedManager(root);
        m.reportIncident(TestFixtures.report("mammal", "trapped", "Yard, with comma \"and quotes\"", "2", "yes", "Heavy gloves"));
        m.assignTeam("INC-0007", "T06", new RescueCoordinator("Test Coordinator"));
        m.persistAll();

        IncidentManager reloaded = new IncidentManager(fm(root.resolve("data")));
        LoadSummary s = reloaded.loadData();
        assertEquals(14, s.incidentsLoaded());
        assertTrue(s.warnings().toString(), s.warnings().isEmpty());
        for (RescueIncident original : m.getAllIncidents()) {
            RescueIncident copy = reloaded.getIncident(original.getIncidentId());
            assertEquals(original.getPriorityScore(), copy.getPriorityScore());
            assertEquals(original.getStatus(), copy.getStatus());
            assertEquals(original.getAssignedTeamId(), copy.getAssignedTeamId());
            assertEquals(original.getLocation(), copy.getLocation());
            assertEquals(original.getSpecialRequirements(), copy.getSpecialRequirements());
            assertEquals(original.getReportedAt(), copy.getReportedAt());
        }
        assertEquals(IncidentStatus.ASSIGNED, reloaded.getIncident("INC-0007").getStatus());
        assertEquals(m.getTeam("T06").getWorkload(), reloaded.getTeam("T06").getWorkload());
    }

    @Test
    public void savingLeavesNoTemporaryFileBehind() throws Exception {
        Path root = tmp.getRoot().toPath();
        IncidentManager m = TestFixtures.loadedManager(root);
        m.persistAll();
        try (var files = Files.list(root.resolve("data"))) {
            assertTrue(files.noneMatch(p -> p.getFileName().toString().endsWith(".tmp")));
        }
    }

    @Test
    public void badRowsAreSkippedWithLineNumbersAndGoodRowsStillLoad() throws Exception {
        Path data = tmp.newFolder("bad").toPath();
        Files.writeString(data.resolve("teams.csv"), "teamId,members,animalCategories,skills,equipment,status,maxIncidents\n"
                + "T1,Ann:Leader,BIRD,CLIMBING,Net,AVAILABLE,2\n"
                + "T2,,BIRD,CLIMBING,Net,AVAILABLE,2\n"                    // no members
                + "T3,Bob:Leader,DRAGON,CLIMBING,Net,AVAILABLE,2\n"        // bad category
                + "T4,Cy:Leader,BIRD,CLIMBING,Net,AVAILABLE,many\n"        // bad number
                + "T1,Dee:Leader,BIRD,CLIMBING,Net,AVAILABLE,2\n"          // duplicate id
                + "T5,Eve:Leader,BIRD\n");                                 // wrong column count
        Files.writeString(data.resolve("incidents.csv"), INCIDENT_HEADER + "\n"
                + "INC-0001,2026-11-02T08:10:00,BIRD,Pigeon,INJURED,Union St,1,No,,Ann,ann@example.com,47,MEDIUM,PENDING_ASSIGNMENT,,,\n"
                + "INC-0002,2026-11-02T08:10:00,LIZARDMAN,x,INJURED,Union St,1,No,,Ann,ann@example.com,47,MEDIUM,PENDING_ASSIGNMENT,,,\n"
                + "INC-0003,2026-11-02T08:10:00,BIRD,x,INJURED,,1,No,,Ann,ann@example.com,47,MEDIUM,PENDING_ASSIGNMENT,,,\n"
                + "INC-0004,2026-11-02T08:10:00,BIRD,x,INJURED,Park,1,No,,Ann,ann@example.com,999,MEDIUM,PENDING_ASSIGNMENT,,,\n"
                + "INC-0005,2026-11-02T08:10:00,BIRD,x,INJURED,Park,1,No,,Ann,ann@example.com,47,URGENT,PENDING_ASSIGNMENT,,,\n"
                + "INC-0001,2026-11-02T08:10:00,BIRD,x,INJURED,Park,1,No,,Ann,ann@example.com,47,MEDIUM,PENDING_ASSIGNMENT,,,\n"
                + "INC-0007,2026-11-02T08:10:00,BIRD,x,INJURED,Park,1,No,,Ann,ann@example.com,47,MEDIUM,ASSIGNED,,,\n"
                + "INC-0008,not-a-date,BIRD,x,INJURED,Park,1,No,,Ann,ann@example.com,47,MEDIUM,PENDING_ASSIGNMENT,,,\n");
        LoadResult<RescueTeam> teams = fm(data).loadTeams();
        LoadResult<RescueIncident> incidents = fm(data).loadIncidents();
        assertEquals(1, teams.getItems().size());
        assertEquals(5, teams.getErrors().size());
        assertEquals(1, incidents.getItems().size());
        assertEquals(7, incidents.getErrors().size());
        assertTrue(teams.getErrors().get(0).contains("Line 3"));
        assertTrue(incidents.getErrors().toString().contains("Invalid animal type"));
        assertTrue(incidents.getErrors().toString().contains("A location is required"));
        assertTrue(incidents.getErrors().toString().contains("outside the range"));
        assertTrue(incidents.getErrors().toString().contains("Invalid priority"));
        assertTrue(incidents.getErrors().toString().contains("Duplicate incident ID"));
    }

    @Test
    public void wrongHeaderIsRejected() throws Exception {
        Path data = tmp.newFolder("hdr").toPath();
        Files.writeString(data.resolve("teams.csv"), "id,name\nT1,x\n");
        try {
            fm(data).loadTeams();
            fail();
        } catch (InvalidCsvDataException expected) {
            assertTrue(expected.getMessage().contains("unexpected header"));
        }
    }

    @Test
    public void emptyFileIsRejected() throws Exception {
        Path data = tmp.newFolder("empty").toPath();
        Files.writeString(data.resolve("teams.csv"), "");
        try {
            fm(data).loadTeams();
            fail();
        } catch (InvalidCsvDataException expected) {
            // ok
        }
    }

    @Test
    public void missingTeamsFileGivesFileOperationException() throws Exception {
        Path data = tmp.newFolder("none").toPath();
        try {
            fm(data).loadTeams();
            fail();
        } catch (FileOperationException expected) {
            assertTrue(expected.getMessage().contains("not found"));
        }
    }

    @Test
    public void missingIncidentFileMeansNoIncidents() throws Exception {
        Path data = tmp.newFolder("noinc").toPath();
        assertTrue(fm(data).loadIncidents().getItems().isEmpty());
    }

    @Test
    public void unwritableLocationGivesFileOperationException() throws Exception {
        Path blocker = tmp.newFile("blocker").toPath();            // a FILE where a directory is needed
        FileManager broken = new FileManager(blocker.resolve("sub"), tmp.getRoot().toPath().resolve("reports"));
        try {
            broken.saveIncidents(List.of());
            fail();
        } catch (FileOperationException expected) {
            assertTrue(expected.getMessage(), expected.getMessage().length() > 5);
        }
    }

    @Test
    public void byteOrderMarkAndBlankLinesAreTolerated() throws Exception {
        Path data = tmp.newFolder("bom").toPath();
        Files.write(data.resolve("teams.csv"), ("﻿teamId,members,animalCategories,skills,equipment,status,maxIncidents\n\n"
                + "T1,Ann:Leader,BIRD,CLIMBING,Net,AVAILABLE,2\n").getBytes(StandardCharsets.UTF_8));
        assertEquals(1, fm(data).loadTeams().getItems().size());
    }

    @Test
    public void assignedIncidentToUnknownTeamReturnsToPendingOnLoad() throws Exception {
        Path data = tmp.newFolder("orphan").toPath();
        Files.writeString(data.resolve("teams.csv"), "teamId,members,animalCategories,skills,equipment,status,maxIncidents\n"
                + "T1,Ann:Leader,BIRD,CLIMBING,Net,AVAILABLE,2\n");
        Files.writeString(data.resolve("incidents.csv"), INCIDENT_HEADER + "\n"
                + "INC-0001,2026-11-02T08:10:00,BIRD,x,INJURED,Park,1,No,,Ann,ann@example.com,47,MEDIUM,ASSIGNED,T99,Boss,\n");
        IncidentManager m = new IncidentManager(fm(data));
        LoadSummary s = m.loadData();
        assertEquals(1, s.warnings().size());
        assertEquals(IncidentStatus.PENDING_ASSIGNMENT, m.getIncident("INC-0001").getStatus());
    }

    @Test
    public void unavailableTeamsRemainUnavailableAfterSaveAndLoad() throws Exception {
        Path root = tmp.getRoot().toPath();
        IncidentManager m = TestFixtures.loadedManager(root);
        m.persistAll();
        IncidentManager again = new IncidentManager(fm(root.resolve("data")));
        again.loadData();
        assertEquals("Unavailable", again.getTeam("T05").getStatus().getLabel());
    }

}
