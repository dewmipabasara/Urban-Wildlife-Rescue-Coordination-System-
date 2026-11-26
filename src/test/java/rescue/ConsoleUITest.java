package rescue;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import rescue.model.IncidentStatus;
import rescue.model.RescueCoordinator;
import rescue.service.IncidentManager;
import rescue.ui.ConsoleUI;

/** User-acceptance style tests that drive the console menu with scripted input (RGU ID 2522837). */
public class ConsoleUITest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private String run(IncidentManager m, String... lines) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream out = new PrintStream(bytes, true, StandardCharsets.UTF_8);
        new ConsoleUI(new BufferedReader(new StringReader(String.join("\n", lines) + "\n")), out, m,
                new RescueCoordinator("UAT Coordinator")).run();
        return bytes.toString(StandardCharsets.UTF_8);
    }

    @Test
    public void reportingAnIncidentShowsIdPriorityAndSuggestedTeams() throws Exception {
        IncidentManager m = TestFixtures.loadedManager(tmp.getRoot().toPath());
        String screen = run(m, "1", "mammal", "badger", "injured", "A90 dual carriageway", "1", "yes", "", "Taxi driver",
                "07700 900102", "no", "no", "0");
        assertTrue(screen, screen.contains("ID       : INC-0014"));
        assertTrue(screen, screen.contains("Critical"));
        assertTrue(screen, screen.contains("Suitable teams (best first)"));
        assertEquals(IncidentStatus.PENDING_ASSIGNMENT, m.getIncident("INC-0014").getStatus());
    }

    @Test
    public void invalidAnswersAreRepromptedWithAClearMessage() throws Exception {
        IncidentManager m = TestFixtures.loadedManager(tmp.getRoot().toPath());
        String screen = run(m, "1", "dragon", "bird", "", "hurt", "injured", "   ", "Park", "0", "x", "1", "maybe", "yes", "",
                "Ann", "12", "ann@example.com", "no", "no", "0");
        assertTrue(screen, screen.contains("Invalid: Invalid animal type 'dragon'"));
        assertTrue(screen, screen.contains("Invalid: Invalid condition 'hurt'"));
        assertTrue(screen, screen.contains("A location is required"));
        assertTrue(screen, screen.contains("Number of animals must be between 1 and"));
        assertTrue(screen, screen.contains("Immediate danger must be Yes or No"));
        assertTrue(screen, screen.contains("must be a valid phone number or e-mail"));
        assertTrue(screen, screen.contains("Incident recorded."));
    }

    @Test
    public void assigningAnUnavailableTeamShowsAFriendlyError() throws Exception {
        IncidentManager m = TestFixtures.loadedManager(tmp.getRoot().toPath());
        String screen = run(m, "7", "INC-0007", "T05", "0");
        assertTrue(screen, screen.contains("CANNOT ASSIGN (team unavailable)"));
        assertTrue(screen, screen.contains("Goodbye"));
    }

    @Test
    public void unknownIncidentIsReportedNotCrashed() throws Exception {
        IncidentManager m = TestFixtures.loadedManager(tmp.getRoot().toPath());
        String screen = run(m, "3", "INC-4242", "0");
        assertTrue(screen, screen.contains("ERROR: No incident with ID 'INC-4242'"));
    }

    @Test
    public void invalidMenuChoiceAndEndOfInputAreHandled() throws Exception {
        IncidentManager m = TestFixtures.loadedManager(tmp.getRoot().toPath());
        String screen = run(m, "banana", "99");           // no "0": input simply ends
        assertTrue(screen, screen.contains("Please enter a number from 0 to 11."));
        assertTrue(screen, screen.contains("Goodbye"));
    }

    @Test
    public void cancelAbandonsAnOperationWithoutSavingAnything() throws Exception {
        IncidentManager m = TestFixtures.loadedManager(tmp.getRoot().toPath());
        String screen = run(m, "1", "bird", "", "cancel", "0");
        assertTrue(screen, screen.contains("(cancelled)"));
        assertEquals(13, m.getAllIncidents().size());
    }

    @Test
    public void concurrentSimulationShowsAcceptedAndRejectedReports() throws Exception {
        IncidentManager m = TestFixtures.loadedManager(tmp.getRoot().toPath());
        String screen = run(m, "10", "6", "0");
        assertTrue(screen, screen.contains("6 accepted, 2 rejected"));
        assertTrue(screen, screen.contains("REJECTED: Invalid animal type 'dragon'"));
        assertEquals(19, m.getAllIncidents().size());
    }

    @Test
    public void processingPendingIncidentsAssignsCriticalFirst() throws Exception {
        IncidentManager m = TestFixtures.loadedManager(tmp.getRoot().toPath());
        String screen = run(m, "9", "yes", "0");
        assertTrue(screen, screen.contains("INC-0007: Assigned to"));
        assertTrue(screen, screen.contains("remains Pending Assignment"));
    }

    @Test
    public void registeringATeamThroughTheMenuSavesIt() throws Exception {
        IncidentManager m = TestFixtures.loadedManager(tmp.getRoot().toPath());
        String screen = run(m, "4", "T07", "Zoe Park:Leader, Sam Roy:Handler", "bird, reptile", "climbing, trauma first aid",
                "Net, Ladder", "2", "5", "0");
        assertTrue(screen, screen.contains("Team T07 registered and saved."));
        assertEquals(7, m.getAllTeams().size());
    }
}
