package rescue.model;

import rescue.exception.InvalidAnimalTypeException;

/**
 * Broad animal categories used for reporting and for matching incidents to rescue teams.
 *
 * @author RGU ID 2522837
 */
public enum AnimalType {
    BIRD("Bird"),
    REPTILE("Reptile"),
    MAMMAL("Mammal"),
    AMPHIBIAN("Amphibian");

    private final String label;

    AnimalType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /**
     * Converts free text into an animal type (case-insensitive, surrounding spaces ignored).
     *
     * @throws InvalidAnimalTypeException if the text is blank or not a supported category
     */
    public static AnimalType parse(String text) throws InvalidAnimalTypeException {
        if (text == null || text.isBlank()) {
            throw new InvalidAnimalTypeException("Animal type is required (bird, reptile, mammal or amphibian)");
        }
        String key = text.trim().toUpperCase();
        for (AnimalType t : values()) {
            if (t.name().equals(key)) {
                return t;
            }
        }
        throw new InvalidAnimalTypeException("Invalid animal type '" + text.trim()
                + "'. Supported types: bird, reptile, mammal, amphibian");
    }

    @Override
    public String toString() {
        return label;
    }
}
