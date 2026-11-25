package rescue.service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.logging.Logger;

import rescue.exception.InvalidPriorityException;
import rescue.exception.RescueException;
import rescue.model.Priority;
import rescue.model.RescueIncident;
import rescue.util.AppLogger;

/**
 * Calculates and records incident priorities, either one at a time or for many incidents concurrently
 * using a fixed thread pool.
 *
 * @author RGU ID 2522837
 */
public class PriorityCalculator {

    private static final Logger LOG = AppLogger.get(PriorityCalculator.class);

    private final PriorityStrategy strategy;

    public PriorityCalculator() {
        this(new WeightedPriorityStrategy());
    }

    public PriorityCalculator(PriorityStrategy strategy) {
        this.strategy = strategy;
    }

    /**
     * Scores an incident and stores the result on it.
     *
     * @return the resulting priority category
     * @throws InvalidPriorityException if the strategy returns a score outside 0-100
     */
    public Priority assess(RescueIncident incident) throws InvalidPriorityException {
        int score = strategy.calculateScore(incident);
        incident.applyPriority(score);
        LOG.info("Assessed " + incident.getIncidentId() + " score=" + score + " priority=" + incident.getPriority());
        return incident.getPriority();
    }

    /**
     * Assesses many incidents in parallel. Results are returned in the same order as the input.
     *
     * @param incidents the incidents to assess
     * @param threads   size of the thread pool (at least 1)
     * @throws RescueException if any assessment fails or the calling thread is interrupted
     */
    public List<PriorityAssessment> assessAll(Collection<RescueIncident> incidents, int threads) throws RescueException {
        if (incidents.isEmpty()) {
            return new ArrayList<>();
        }
        ExecutorService pool = Executors.newFixedThreadPool(Math.max(1, Math.min(threads, incidents.size())));
        try {
            List<Future<PriorityAssessment>> futures = new ArrayList<>();
            for (RescueIncident incident : incidents) {
                Callable<PriorityAssessment> task = () -> {
                    Priority p = assess(incident);
                    return new PriorityAssessment(incident.getIncidentId(), incident.getPriorityScore(), p,
                            Thread.currentThread().getName());
                };
                futures.add(pool.submit(task));
            }
            List<PriorityAssessment> results = new ArrayList<>();
            for (Future<PriorityAssessment> f : futures) {
                results.add(f.get());
            }
            return results;
        } catch (ExecutionException e) {
            if (e.getCause() instanceof RescueException) {
                throw (RescueException) e.getCause();
            }
            throw new RescueException("Priority assessment failed: " + e.getCause(), e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RescueException("Priority assessment was interrupted", e);
        } finally {
            pool.shutdownNow();
        }
    }
}
