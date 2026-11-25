package rescue.service;

/**
 * Raw (unvalidated) data entered by a reporter. It holds plain text exactly as typed or read from a file;
 * {@link IncidentManager} validates it and turns it into a {@code RescueIncident}.
 *
 * @param animalType         bird, reptile, mammal or amphibian
 * @param species            optional species, e.g. "pigeon"
 * @param condition          injured, trapped, displaced or abandoned
 * @param location           approximate location
 * @param animalCount        number of animals (text so that bad input can be reported)
 * @param immediateDanger    yes/no
 * @param specialRequirements comma-separated equipment, e.g. "Ladder, Animal carrier"
 * @param reporterName       name of the reporter
 * @param reporterContact    phone number or e-mail address
 * @param staffReporter      true if reported by organisation staff
 * @author RGU ID 2522837
 */
public record IncidentReport(String animalType, String species, String condition, String location,
                             String animalCount, String immediateDanger, String specialRequirements,
                             String reporterName, String reporterContact, boolean staffReporter) {
}
