package rescue.model;

import rescue.exception.InvalidAnimalTypeException;

/**
 * Factory that creates the correct {@link Animal} subclass from the type entered by a user or read
 * from a CSV file. Centralising creation means an invalid type is rejected in exactly one place.
 *
 * @author RGU ID 2522837
 */
public final class AnimalFactory {

    private AnimalFactory() {
        // static factory - not instantiable
    }

    /**
     * @param type    animal type text, e.g. "bird"
     * @param species optional species description, e.g. "pigeon" (may be null)
     * @throws InvalidAnimalTypeException if the type is blank or unsupported
     */
    public static Animal create(String type, String species) throws InvalidAnimalTypeException {
        return create(AnimalType.parse(type), species);
    }

    /** Creates an animal for an already-parsed type. */
    public static Animal create(AnimalType type, String species) {
        switch (type) {
            case BIRD:
                return new Bird(species);
            case REPTILE:
                return new Reptile(species);
            case MAMMAL:
                return new Mammal(species);
            case AMPHIBIAN:
                return new Amphibian(species);
            default:
                throw new IllegalStateException("Unhandled animal type " + type);
        }
    }
}
