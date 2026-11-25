package rescue.service;

import rescue.model.Priority;

/**
 * Result of assessing one incident. Records which thread did the work so that concurrent processing
 * can be demonstrated and tested.
 *
 * @param incidentId the incident that was assessed
 * @param score      the calculated score (0-100)
 * @param priority   the resulting category
 * @param threadName name of the thread that performed the calculation
 * @author RGU ID 2522837
 */
public record PriorityAssessment(String incidentId, int score, Priority priority, String threadName) {
}
