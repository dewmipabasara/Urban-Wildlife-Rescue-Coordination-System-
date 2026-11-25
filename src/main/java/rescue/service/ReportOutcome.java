package rescue.service;

import rescue.model.RescueIncident;

/**
 * Outcome of one report processed in a concurrent batch: either the created incident or an error message.
 *
 * @param index      position of the report in the submitted list (0-based)
 * @param incident   the created incident, or null if the report was rejected
 * @param error      the rejection reason, or null on success
 * @param threadName the worker thread that processed the report
 * @author RGU ID 2522837
 */
public record ReportOutcome(int index, RescueIncident incident, String error, String threadName) {

    public boolean isSuccess() {
        return incident != null;
    }
}
