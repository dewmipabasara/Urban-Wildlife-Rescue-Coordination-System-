package rescue.service;

import java.util.List;

/**
 * Summary of loading the CSV files at start-up.
 *
 * @param teamsLoaded     number of teams successfully loaded
 * @param incidentsLoaded number of incidents successfully loaded
 * @param warnings        rows that were rejected or repaired, with the reason
 * @author RGU ID 2522837
 */
public record LoadSummary(int teamsLoaded, int incidentsLoaded, List<String> warnings) {
}
