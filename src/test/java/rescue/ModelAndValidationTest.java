package rescue;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.junit.Test;

import rescue.exception.InvalidAnimalTypeException;
import rescue.exception.InvalidInputException;
import rescue.exception.InvalidPriorityException;
import rescue.exception.InvalidStatusTransitionException;
import rescue.exception.InvalidTeamException;
import rescue.exception.MissingLocationException;
import rescue.exception.RescueException;
import rescue.exception.TeamUnavailableException;
import rescue.model.Animal;
import rescue.model.AnimalFactory;
import rescue.model.AnimalType;
import rescue.model.Bird;
import rescue.model.Condition;
import rescue.model.Equipment;
import rescue.model.IncidentStatus;
import rescue.model.Mammal;
import rescue.model.Priority;
import rescue.model.Reporter;
import rescue.model.RescueIncident;
import rescue.model.RescueSkill;
import rescue.model.RescueTeam;
import rescue.model.TeamMember;
import rescue.model.TeamStatus;
import rescue.util.CsvUtil;
import rescue.util.InputValidator;

/** Unit tests for the domain model and the input validation rules (RGU ID 2522837). */
public class ModelAndValidationTest {

    private RescueIncident incident(String id, Animal a, Condition c, String loc) throws RescueException {
        return new RescueIncident(id, a, c, loc, 1, false, Set.of(), new Reporter("Ann", "ann@example.com"),
                LocalDateTime.of(2026, 11, 1, 9, 0));
    }

    // ---- UT-01 .. polymorphism / factory

    @Test
    public void factoryCreatesCorrectSubclassAndPolymorphicBehaviourDiffers() throws Exception {
        Animal bird = AnimalFactory.create("BIRD", "pigeon");
        Animal mammal = AnimalFactory.create(" Mammal ", "fox");
        assertTrue(bird instanceof Bird);
        assertTrue(mammal instanceof Mammal);
        assertEquals(AnimalType.BIRD, bird.getType());
        assertTrue(bird.standardEquipment().contains(Equipment.of("net")));      // case-insensitive equality
        assertTrue(mammal.standardEquipment().contains(Equipment.of("Animal carrier")));
        assertTrue(bird.vulnerabilityBonus() != mammal.vulnerabilityBonus());
    }

    @Test(expected = InvalidAnimalTypeException.class)
    public void invalidAnimalTypeIsRejected() throws Exception {
        AnimalFactory.create("dragon", "");
    }

    @Test(expected = InvalidAnimalTypeException.class)
    public void blankAnimalTypeIsRejected() throws Exception {
        AnimalType.parse("  ");
    }

    // ---- priority categories

    @Test
    public void priorityBoundaries() throws Exception {
        assertEquals(Priority.LOW, Priority.fromScore(0));
        assertEquals(Priority.LOW, Priority.fromScore(29));
        assertEquals(Priority.MEDIUM, Priority.fromScore(30));
        assertEquals(Priority.MEDIUM, Priority.fromScore(49));
        assertEquals(Priority.HIGH, Priority.fromScore(50));
        assertEquals(Priority.HIGH, Priority.fromScore(69));
        assertEquals(Priority.CRITICAL, Priority.fromScore(70));
        assertEquals(Priority.CRITICAL, Priority.fromScore(100));
    }

    @Test
    public void priorityOutOfRangeIsRejected() {
        for (int bad : new int[]{-1, 101, 1000}) {
            try {
                Priority.fromScore(bad);
                fail("expected InvalidPriorityException for " + bad);
            } catch (InvalidPriorityException expected) {
                assertTrue(expected.getMessage().contains(String.valueOf(bad)));
            }
        }
    }

    @Test(expected = InvalidPriorityException.class)
    public void unknownPriorityTextIsRejected() throws Exception {
        Priority.parse("urgent");
    }

    // ---- incident life-cycle

    @Test
    public void lifecycleAllowsNormalPathAndBlocksIllegalMoves() throws Exception {
        RescueIncident i = incident("INC-0001", new Bird("x"), Condition.INJURED, "Park");
        assertEquals(IncidentStatus.PENDING_ASSIGNMENT, i.getStatus());
        i.assignTo("T01", "Coordinator");
        assertEquals(IncidentStatus.ASSIGNED, i.getStatus());
        i.changeStatus(IncidentStatus.IN_PROGRESS);
        i.changeStatus(IncidentStatus.COMPLETED);
        assertTrue(i.getCompletedAt() != null);
        try {
            i.changeStatus(IncidentStatus.IN_PROGRESS);
            fail("completed incidents are terminal");
        } catch (InvalidStatusTransitionException expected) {
            // ok
        }
    }

    @Test(expected = InvalidStatusTransitionException.class)
    public void cannotJumpFromPendingToCompleted() throws Exception {
        incident("INC-0002", new Bird("x"), Condition.INJURED, "Park").changeStatus(IncidentStatus.COMPLETED);
    }

    @Test
    public void returningToPendingClearsTheTeam() throws Exception {
        RescueIncident i = incident("INC-0003", new Bird("x"), Condition.INJURED, "Park");
        i.assignTo("T01", "Coordinator");
        i.changeStatus(IncidentStatus.PENDING_ASSIGNMENT);
        assertNull(i.getAssignedTeamId());
    }

    // ---- constructor validation

    @Test(expected = MissingLocationException.class)
    public void missingLocationIsRejected() throws Exception {
        incident("INC-0004", new Bird("x"), Condition.INJURED, "   ");
    }

    @Test(expected = InvalidInputException.class)
    public void zeroAnimalsIsRejected() throws Exception {
        new RescueIncident("INC-0005", new Bird("x"), Condition.INJURED, "Park", 0, false, Set.of(),
                new Reporter("Ann", "ann@example.com"), null);
    }

    @Test(expected = InvalidInputException.class)
    public void reporterWithoutContactIsRejected() throws Exception {
        new Reporter("Ann", " ");
    }

    // ---- derived requirements

    @Test
    public void ladderRequirementImpliesClimbingSkill() throws Exception {
        RescueIncident i = new RescueIncident("INC-0006", new Bird("x"), Condition.TRAPPED, "Roof", 1, false,
                InputValidator.parseEquipmentList("Ladder"), new Reporter("Ann", "ann@example.com"), null);
        assertTrue(i.getRequiredSkills().contains(RescueSkill.CLIMBING));
        assertTrue(i.getRequiredSkills().contains(RescueSkill.ENTRAPMENT_RELEASE));
        assertTrue(i.getRequiredEquipment().contains(Equipment.of("net")));
        assertTrue(i.getRequiredEquipment().contains(Equipment.of("LADDER")));
    }

    // ---- team rules

    @Test
    public void teamCapacityIsEnforced() throws Exception {
        RescueTeam t = TestFixtures.team("T9", 2, AnimalType.BIRD);
        assertEquals(TeamStatus.AVAILABLE, t.getStatus());
        t.assignIncident("A");
        t.assignIncident("B");
        assertEquals(TeamStatus.ASSIGNED, t.getStatus());
        assertFalse(t.canAccept());
        try {
            t.assignIncident("C");
            fail("third incident must be refused");
        } catch (TeamUnavailableException expected) {
            // ok
        }
        t.releaseIncident("A");
        assertTrue(t.canAccept());
    }

    @Test
    public void unavailableTeamRefusesWork() throws Exception {
        RescueTeam t = TestFixtures.team("T9", 2, AnimalType.BIRD);
        t.setUnavailable(true);
        assertEquals(TeamStatus.UNAVAILABLE, t.getStatus());
        try {
            t.assignIncident("A");
            fail();
        } catch (TeamUnavailableException expected) {
            // ok
        }
    }

    @Test
    public void invalidTeamsAreRejected() {
        List<TeamMember> none = List.of();
        try {
            new RescueTeam("T1", none, EnumSet.of(AnimalType.BIRD), EnumSet.noneOf(RescueSkill.class), Set.of(),
                    TeamStatus.AVAILABLE, 1);
            fail("no members");
        } catch (InvalidTeamException expected) {
            // ok
        }
        try {
            new RescueTeam(" ", List.of(), EnumSet.noneOf(AnimalType.class), EnumSet.noneOf(RescueSkill.class), Set.of(),
                    TeamStatus.AVAILABLE, 1);
            fail("blank id");
        } catch (InvalidTeamException expected) {
            // ok
        }
    }

    // ---- validator and CSV helper

    @Test
    public void validatorAcceptsAndRejectsCorrectly() throws Exception {
        assertEquals(3, InputValidator.parsePositiveInt("3", "n", 10));
        assertTrue(InputValidator.parseYesNo("Y", "d"));
        assertFalse(InputValidator.parseYesNo("no", "d"));
        assertEquals("07700 900123", InputValidator.requireContact("07700 900123"));
        assertEquals("a@b.co", InputValidator.requireContact("a@b.co"));
        for (String bad : new String[]{"0", "-4", "abc", "11", "", "2.5"}) {
            try {
                InputValidator.parsePositiveInt(bad, "n", 10);
                fail("should reject '" + bad + "'");
            } catch (InvalidInputException expected) {
                // ok
            }
        }
        for (String bad : new String[]{"maybe", "", "1"}) {
            try {
                InputValidator.parseYesNo(bad, "d");
                fail("should reject '" + bad + "'");
            } catch (InvalidInputException expected) {
                // ok
            }
        }
        for (String bad : new String[]{"123", "not a contact", "a@b", ""}) {
            try {
                InputValidator.requireContact(bad);
                fail("should reject '" + bad + "'");
            } catch (InvalidInputException expected) {
                // ok
            }
        }
    }

    @Test
    public void csvQuotingRoundTrips() throws Exception {
        String line = CsvUtil.join(List.of("a", "Union Street, Aberdeen", "say \"hi\"", ""));
        assertEquals(List.of("a", "Union Street, Aberdeen", "say \"hi\"", ""), CsvUtil.parseLine(line, 1));
    }

    @Test(expected = rescue.exception.InvalidCsvDataException.class)
    public void unterminatedQuoteIsInvalidCsv() throws Exception {
        CsvUtil.parseLine("a,\"unterminated", 7);
    }
}
