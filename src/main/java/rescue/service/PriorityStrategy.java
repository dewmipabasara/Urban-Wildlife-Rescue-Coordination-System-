package rescue.service;

import rescue.model.RescueIncident;

/**
 * Abstraction for "how urgent is this incident?". Keeping the scoring rule behind an interface means the
 * weights can be changed, or a different rule plugged in, without touching {@link PriorityCalculator}
 * (Strategy pattern, Gamma et al., 1994).
 *
 * @author RGU ID 2522837
 */
public interface PriorityStrategy {

    /** @return a score from 0 (least urgent) to 100 (most urgent) */
    int calculateScore(RescueIncident incident);
}
