package rescue;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import rescue.exception.RescueException;
import rescue.exception.TeamUnavailableException;
import rescue.io.FileManager;
import rescue.model.AnimalType;
import rescue.model.IncidentStatus;
import rescue.model.RescueCoordinator;
import rescue.model.RescueIncident;
import rescue.service.IncidentManager;
import rescue.service.IncidentReport;
import rescue.service.PriorityAssessment;
import rescue.service.PriorityCalculator;
import rescue.service.ReportOutcome;

/** Concurrency and thread-safety tests (RGU ID 2522837). */
public class ConcurrencyTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    @Test(timeout = 20000)
    public void manyReportsAtOnceGetDistinctIdsAndAllAreSaved() throws Exception {
        IncidentManager m = TestFixtures.emptyManager(tmp.getRoot().toPath());
        List<IncidentReport> reports = new ArrayList<>();
        for (int i = 0; i < 200; i++) {
            reports.add(TestFixtures.birdReport());
        }
        List<ReportOutcome> outcomes = m.reportConcurrently(reports, 8);
        assertEquals(200, outcomes.size());
        Set<String> ids = new HashSet<>();
        Set<String> threads = new HashSet<>();
        for (ReportOutcome o : outcomes) {
            assertTrue(o.isSuccess());
            assertTrue("duplicate id " + o.incident().getIncidentId(), ids.add(o.incident().getIncidentId()));
            threads.add(o.threadName());
        }
        assertEquals(200, m.getAllIncidents().size());
        assertTrue("work should be spread over several threads", threads.size() > 1);

        IncidentManager reloaded = new IncidentManager(new FileManager(tmp.getRoot().toPath().resolve("data"), tmp.getRoot().toPath()));
        assertEquals(200, reloaded.loadData().incidentsLoaded());   // file integrity: nothing lost or corrupted
    }

    @Test(timeout = 20000)
    public void invalidReportsInABatchFailIndependently() throws Exception {
        IncidentManager m = TestFixtures.emptyManager(tmp.getRoot().toPath());
        List<IncidentReport> reports = List.of(TestFixtures.birdReport(),
                TestFixtures.report("dragon", "injured", "Park", "1", "no", ""),
                TestFixtures.birdReport(),
                TestFixtures.report("bird", "injured", "", "1", "no", ""));
        List<ReportOutcome> outcomes = m.reportConcurrently(reports, 4);
        assertEquals(List.of(true, false, true, false),
                outcomes.stream().map(ReportOutcome::isSuccess).collect(Collectors.toList()));
        assertEquals(2, m.getAllIncidents().size());
    }

    @Test(timeout = 30000)
    public void teamWithOneFreeSlotIsAssignedToExactlyOneIncidentWhenManyThreadsRace() throws Exception {
        IncidentManager m = TestFixtures.emptyManager(tmp.getRoot().toPath(), TestFixtures.team("T1", 1, AnimalType.BIRD, "Net"));
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            ids.add(m.reportIncident(TestFixtures.birdReport()).getIncidentId());
        }
        RescueCoordinator coordinator = new RescueCoordinator("Racer");
        ExecutorService pool = Executors.newFixedThreadPool(16);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();
        for (String id : ids) {
            results.add(pool.submit((Callable<Boolean>) () -> {
                start.await();
                try {
                    m.assignTeam(id, "T1", coordinator);
                    return true;
                } catch (TeamUnavailableException e) {
                    return false;
                }
            }));
        }
        start.countDown();
        int winners = 0;
        for (Future<Boolean> f : results) {
            if (f.get(20, TimeUnit.SECONDS)) {
                winners++;
            }
        }
        pool.shutdownNow();
        assertEquals("exactly one thread may win the single slot", 1, winners);
        assertEquals(1, m.getTeam("T1").getWorkload());
        long assigned = m.getAllIncidents().stream().filter(i -> i.getStatus() == IncidentStatus.ASSIGNED).count();
        assertEquals(1, assigned);
    }

    @Test(timeout = 30000)
    public void teamCapacityNeverExceededUnderLoad() throws Exception {
        IncidentManager m = TestFixtures.emptyManager(tmp.getRoot().toPath(),
                TestFixtures.team("T1", 3, AnimalType.BIRD, "Net"), TestFixtures.team("T2", 2, AnimalType.BIRD, "Net"));
        for (int i = 0; i < 30; i++) {
            m.reportIncident(TestFixtures.birdReport());
        }
        m.autoAssignPending(new RescueCoordinator("Auto"));
        assertEquals(3, m.getTeam("T1").getWorkload());
        assertEquals(2, m.getTeam("T2").getWorkload());
        assertEquals(25, m.getPendingIncidents().size());
    }

    @Test(timeout = 20000)
    public void concurrentPriorityCalculationMatchesSequentialAndKeepsOrder() throws Exception {
        IncidentManager m = TestFixtures.loadedManager(tmp.getRoot().toPath());
        List<RescueIncident> incidents = m.getAllIncidents();
        List<Integer> before = incidents.stream().map(RescueIncident::getPriorityScore).collect(Collectors.toList());
        List<PriorityAssessment> results = new PriorityCalculator().assessAll(incidents, 4);
        assertEquals(incidents.size(), results.size());
        for (int i = 0; i < results.size(); i++) {
            assertEquals(incidents.get(i).getIncidentId(), results.get(i).incidentId());      // order preserved
            assertEquals(incidents.get(i).getPriorityScore(), results.get(i).score());
        }
        // the sample file's stored scores were produced by the same rule, so recalculation agrees with them
        for (int i = 0; i < incidents.size(); i++) {
            assertEquals(incidents.get(i).getIncidentId(), before.get(i).intValue(), incidents.get(i).getPriorityScore());
        }
    }

    @Test(timeout = 20000)
    public void concurrentSaveAndReportDoNotCorruptTheFile() throws Exception {
        IncidentManager m = TestFixtures.emptyManager(tmp.getRoot().toPath());
        ExecutorService pool = Executors.newFixedThreadPool(8);
        List<Future<?>> fs = new ArrayList<>();
        for (int i = 0; i < 60; i++) {
            fs.add(pool.submit(() -> {
                try {
                    m.reportIncident(TestFixtures.birdReport());   // each call also saves the whole file
                } catch (RescueException e) {
                    throw new IllegalStateException(e);
                }
            }));
        }
        for (Future<?> f : fs) {
            f.get(15, TimeUnit.SECONDS);
        }
        pool.shutdownNow();
        IncidentManager reloaded = new IncidentManager(new FileManager(tmp.getRoot().toPath().resolve("data"), tmp.getRoot().toPath()));
        assertTrue(reloaded.loadData().warnings().isEmpty());
        assertEquals(60, reloaded.getAllIncidents().size());
    }
}
