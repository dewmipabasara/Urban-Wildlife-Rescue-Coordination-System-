package rescue;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import rescue.exception.DuplicateIncidentException;
import rescue.exception.IncidentNotFoundException;
import rescue.exception.InvalidAnimalTypeException;
import rescue.exception.InvalidInputException;
import rescue.exception.InvalidStatusTransitionException;
import rescue.exception.InvalidTeamException;
import rescue.exception.MissingEquipmentException;
import rescue.exception.MissingLocationException;
import rescue.exception.TeamNotFoundException;
import rescue.exception.TeamNotSuitableException;
import rescue.exception.TeamUnavailableException;
import rescue.model.AnimalType;
import rescue.model.IncidentStatus;
import rescue.model.Priority;
import rescue.model.RescueCoordinator;
import rescue.model.RescueIncident;
import rescue.model.RescueTeam;
import rescue.service.IncidentManager;
import rescue.service.IncidentReport;
import rescue.service.TeamMatch;
import rescue.service.WeightedPriorityStrategy;

/** Tests for priority scoring, team matching and the incident workflow (RGU ID 2522837). */
public class ServiceTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private final RescueCoordinator coordinator = coordinator();

    private static RescueCoordinator coordinator() {
        try {
            return new RescueCoordinator("Test Coordinator");
        } catch (InvalidInputException e) {
            throw new IllegalStateException(e);
        }
    }

    // ---------------------------------------------------------------- priority

    @Test
    public void criticalScenarioScoresCritical() throws Exception {
        IncidentManager m = TestFixtures.emptyManager(tmp.getRoot().toPath());
        // injured 40 + danger 30 + 1 animal 3 + dual carriageway 15 + mammal 3 = 91
        RescueIncident i = m.reportIncident(TestFixtures.report("mammal", "injured", "A90 dual carriageway", "1", "yes", ""));
        assertEquals(91, i.getPriorityScore());
        assertEquals(Priority.CRITICAL, i.getPriority());
    }

    @Test
    public void lowScenarioScoresLow() throws Exception {
        IncidentManager m = TestFixtures.emptyManager(tmp.getRoot().toPath());
        // displaced 15 + 1 animal 3 + no risk 0 + reptile bonus
        RescueIncident i = m.reportIncident(TestFixtures.report("reptile", "displaced", "Back garden", "1", "no", ""));
        assertEquals(Priority.LOW, i.getPriority());
        assertTrue(i.getPriorityScore() < 30);
    }

    @Test
    public void scoreIsCappedAtOneHundred() throws Exception {
        IncidentManager m = TestFixtures.emptyManager(tmp.getRoot().toPath());
        RescueIncident i = m.reportIncident(TestFixtures.report("bird", "injured", "Motorway bridge", "50", "yes", ""));
        assertEquals(100, i.getPriorityScore());
    }

    @Test
    public void locationRiskMatchesWholeWordsOnly() {
        assertEquals(15, WeightedPriorityStrategy.environmentalRisk("Motorway"));
        assertEquals(12, WeightedPriorityStrategy.environmentalRisk("Near the River Don"));
        assertEquals(0, WeightedPriorityStrategy.environmentalRisk("Broadway Gardens"));   // contains 'road' but is not it
        assertEquals(0, WeightedPriorityStrategy.environmentalRisk(null));
    }

    @Test
    public void moreDangerNeverLowersPriority() throws Exception {
        IncidentManager m = TestFixtures.emptyManager(tmp.getRoot().toPath());
        RescueIncident calm = m.reportIncident(TestFixtures.report("bird", "trapped", "Garden", "1", "no", ""));
        RescueIncident danger = m.reportIncident(TestFixtures.report("bird", "trapped", "Garden", "1", "yes", ""));
        assertTrue(danger.getPriorityScore() > calm.getPriorityScore());
    }

    @Test
    public void incidentsAreOrderedCriticalFirst() throws Exception {
        IncidentManager m = TestFixtures.loadedManager(tmp.getRoot().toPath());
        List<RescueIncident> all = m.getAllIncidents();
        for (int i = 1; i < all.size(); i++) {
            assertTrue(all.get(i - 1).getPriorityScore() >= all.get(i).getPriorityScore());
        }
        assertEquals(Priority.CRITICAL, all.get(0).getPriority());
    }

    // ---------------------------------------------------------------- reporting

    @Test
    public void reportsGetUniqueSequentialIds() throws Exception {
        IncidentManager m = TestFixtures.emptyManager(tmp.getRoot().toPath());
        String a = m.reportIncident(TestFixtures.birdReport()).getIncidentId();
        String b = m.reportIncident(TestFixtures.birdReport()).getIncidentId();
        assertEquals("INC-0001", a);
        assertEquals("INC-0002", b);
    }

    @Test
    public void idSequenceContinuesAfterLoadingExistingData() throws Exception {
        IncidentManager m = TestFixtures.loadedManager(tmp.getRoot().toPath());
        assertEquals("INC-0014", m.reportIncident(TestFixtures.birdReport()).getIncidentId());
    }

    @Test
    public void invalidReportsAreRejectedWithSpecificExceptions() throws Exception {
        IncidentManager m = TestFixtures.emptyManager(tmp.getRoot().toPath());
        expect(InvalidAnimalTypeException.class, m, TestFixtures.report("dragon", "injured", "Park", "1", "no", ""));
        expect(MissingLocationException.class, m, TestFixtures.report("bird", "injured", "  ", "1", "no", ""));
        expect(InvalidInputException.class, m, TestFixtures.report("bird", "hurt", "Park", "1", "no", ""));
        expect(InvalidInputException.class, m, TestFixtures.report("bird", "injured", "Park", "zero", "no", ""));
        expect(InvalidInputException.class, m, TestFixtures.report("bird", "injured", "Park", "1", "perhaps", ""));
        expect(InvalidInputException.class, m, new IncidentReport("bird", "", "injured", "Park", "1", "no", "",
                "Ann", "no-contact", false));
        assertTrue("nothing should have been saved", m.getAllIncidents().isEmpty());
    }

    private void expect(Class<? extends Exception> type, IncidentManager m, IncidentReport r) throws Exception {
        try {
            m.reportIncident(r);
            fail("expected " + type.getSimpleName());
        } catch (Exception e) {
            assertTrue("wrong exception " + e, type.isInstance(e));
        }
    }

    @Test
    public void duplicateIncidentIdIsRejected() throws Exception {
        IncidentManager m = TestFixtures.loadedManager(tmp.getRoot().toPath());
        RescueIncident existing = m.getIncident("INC-0001");
        try {
            m.addIncident(existing);
            fail("duplicate must be rejected");
        } catch (DuplicateIncidentException expected) {
            assertTrue(expected.getMessage().contains("INC-0001"));
        }
    }

    // ---------------------------------------------------------------- matching

    @Test
    public void matcherOnlyReturnsSuitableTeamsBestFirst() throws Exception {
        IncidentManager m = TestFixtures.loadedManager(tmp.getRoot().toPath());
        List<TeamMatch> matches = m.findSuitableTeams("INC-0007");     // critical mammal on a dual carriageway
        assertFalse(matches.isEmpty());
        for (TeamMatch tm : matches) {
            assertTrue(tm.getTeam().canHandle(AnimalType.MAMMAL));
            assertTrue(tm.getTeam().canAccept());
        }
        for (int i = 1; i < matches.size(); i++) {
            assertTrue(matches.get(i - 1).getScore() >= matches.get(i).getScore());
        }
    }

    @Test
    public void unavailableTeamIsNeverSuggested() throws Exception {
        IncidentManager m = TestFixtures.loadedManager(tmp.getRoot().toPath());
        for (RescueIncident i : m.getPendingIncidents()) {
            for (TeamMatch tm : m.findSuitableTeams(i.getIncidentId())) {
                assertFalse(tm.getTeam().getTeamId().equals("T05"));   // T05 is Unavailable in the sample data
            }
        }
    }

    @Test
    public void incidentStaysPendingWhenNoTeamIsSuitable() throws Exception {
        IncidentManager m = TestFixtures.emptyManager(tmp.getRoot().toPath(), TestFixtures.team("T1", 1, AnimalType.BIRD));
        RescueIncident i = m.reportIncident(TestFixtures.report("mammal", "injured", "Park", "1", "no", ""));
        assertTrue(m.findSuitableTeams(i.getIncidentId()).isEmpty());
        assertEquals(1, m.autoAssignPending(coordinator).size());
        assertEquals(IncidentStatus.PENDING_ASSIGNMENT, i.getStatus());
    }

    @Test
    public void explanationsNameTheReasons() throws Exception {
        IncidentManager m = TestFixtures.loadedManager(tmp.getRoot().toPath());
        List<String> reasons = m.explainUnsuitable("INC-0007", "T05");
        assertTrue(reasons.toString(), reasons.get(0).contains("unavailable"));
    }

    // ---------------------------------------------------------------- assignment and its errors

    @Test
    public void assigningSuitableTeamWorksAndUpdatesBothSides() throws Exception {
        IncidentManager m = TestFixtures.emptyManager(tmp.getRoot().toPath(), TestFixtures.team("T1", 2, AnimalType.BIRD, "Net"));
        RescueIncident i = m.reportIncident(TestFixtures.birdReport());
        m.assignTeam(i.getIncidentId(), "t1", coordinator);               // IDs are case-insensitive
        assertEquals(IncidentStatus.ASSIGNED, i.getStatus());
        assertEquals("T1", i.getAssignedTeamId());
        assertEquals(1, m.getTeam("T1").getWorkload());
        m.updateStatus(i.getIncidentId(), IncidentStatus.COMPLETED);
        assertEquals(0, m.getTeam("T1").getWorkload());
    }

    @Test
    public void assigningAnUnavailableTeamIsRefused() throws Exception {
        IncidentManager m = TestFixtures.loadedManager(tmp.getRoot().toPath());
        try {
            m.assignTeam("INC-0007", "T05", coordinator);
            fail();
        } catch (TeamUnavailableException expected) {
            assertEquals(IncidentStatus.PENDING_ASSIGNMENT, m.getIncident("INC-0007").getStatus());
        }
    }

    @Test
    public void assigningAFullTeamIsRefused() throws Exception {
        IncidentManager m = TestFixtures.emptyManager(tmp.getRoot().toPath(), TestFixtures.team("T1", 1, AnimalType.BIRD, "Net"));
        RescueIncident a = m.reportIncident(TestFixtures.birdReport());
        RescueIncident b = m.reportIncident(TestFixtures.birdReport());
        m.assignTeam(a.getIncidentId(), "T1", coordinator);
        try {
            m.assignTeam(b.getIncidentId(), "T1", coordinator);
            fail();
        } catch (TeamUnavailableException expected) {
            assertEquals(IncidentStatus.PENDING_ASSIGNMENT, b.getStatus());
        }
    }

    @Test
    public void assigningATeamWithoutRequiredEquipmentIsRefused() throws Exception {
        IncidentManager m = TestFixtures.emptyManager(tmp.getRoot().toPath(), TestFixtures.team("T1", 2, AnimalType.BIRD, "Net"));
        RescueIncident i = m.reportIncident(TestFixtures.report("bird", "trapped", "Roof", "1", "no", "Ladder"));
        try {
            m.assignTeam(i.getIncidentId(), "T1", coordinator);
            fail();
        } catch (MissingEquipmentException expected) {
            assertTrue(expected.getMessage().toLowerCase().contains("ladder"));
            assertEquals(0, m.getTeam("T1").getWorkload());
        }
    }

    @Test
    public void assigningATeamThatDoesNotHandleTheAnimalIsRefused() throws Exception {
        IncidentManager m = TestFixtures.emptyManager(tmp.getRoot().toPath(), TestFixtures.team("T1", 2, AnimalType.REPTILE, "Net"));
        RescueIncident i = m.reportIncident(TestFixtures.birdReport());
        try {
            m.assignTeam(i.getIncidentId(), "T1", coordinator);
            fail();
        } catch (TeamNotSuitableException expected) {
            // ok
        }
    }

    @Test
    public void unknownIdsAreReported() throws Exception {
        IncidentManager m = TestFixtures.loadedManager(tmp.getRoot().toPath());
        try {
            m.getIncident("INC-9999");
            fail();
        } catch (IncidentNotFoundException expected) {
            // ok
        }
        try {
            m.getTeam("T99");
            fail();
        } catch (TeamNotFoundException expected) {
            // ok
        }
    }

    @Test
    public void cannotAssignAnAlreadyAssignedIncident() throws Exception {
        IncidentManager m = TestFixtures.loadedManager(tmp.getRoot().toPath());
        try {
            m.assignTeam("INC-0005", "T06", coordinator);   // INC-0005 is already Assigned in the sample data
            fail();
        } catch (InvalidStatusTransitionException expected) {
            // ok
        }
    }

    @Test
    public void duplicateTeamRegistrationIsRejected() throws Exception {
        IncidentManager m = TestFixtures.emptyManager(tmp.getRoot().toPath(), TestFixtures.team("T1", 1, AnimalType.BIRD));
        try {
            m.registerTeam(TestFixtures.team("t1", 1, AnimalType.BIRD));
            fail();
        } catch (InvalidTeamException expected) {
            // ok
        }
    }

    @Test
    public void autoAssignGivesCriticalIncidentsFirstPick() throws Exception {
        // one bird team with room for ONE incident, two pending bird incidents: the critical one must win it
        IncidentManager m = TestFixtures.emptyManager(tmp.getRoot().toPath(), TestFixtures.team("T1", 1, AnimalType.BIRD, "Net"));
        RescueIncident low = m.reportIncident(TestFixtures.report("bird", "displaced", "Garden", "1", "no", ""));
        RescueIncident critical = m.reportIncident(TestFixtures.report("bird", "injured", "Motorway", "1", "yes", ""));
        m.autoAssignPending(coordinator);
        assertEquals(IncidentStatus.ASSIGNED, critical.getStatus());
        assertEquals(IncidentStatus.PENDING_ASSIGNMENT, low.getStatus());
    }

    @Test
    public void reportListsCompletedAndPendingIncidents() throws Exception {
        IncidentManager m = TestFixtures.loadedManager(tmp.getRoot().toPath());
        String text = m.buildReportText();
        assertTrue(text.contains("INC-0002"));   // completed
        assertTrue(text.contains("INC-0007"));   // pending
        Path file = m.generateReport();
        assertTrue(Files.size(file) > 100);
    }

    @Test
    public void concurrentSearchMatchesSequentialSearch() throws Exception {
        IncidentManager m = TestFixtures.loadedManager(tmp.getRoot().toPath());
        Map<String, List<TeamMatch>> concurrent = m.searchPendingConcurrently();
        assertEquals(m.getPendingIncidents().size(), concurrent.size());
        for (Map.Entry<String, List<TeamMatch>> e : concurrent.entrySet()) {
            List<TeamMatch> sequential = m.findSuitableTeams(e.getKey());
            assertEquals(sequential.size(), e.getValue().size());
            for (int i = 0; i < sequential.size(); i++) {
                assertEquals(sequential.get(i).getTeam().getTeamId(), e.getValue().get(i).getTeam().getTeamId());
            }
        }
    }
}
