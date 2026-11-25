package rescue.model;

import java.util.Set;

/**
 * Abstract description of an animal involved in an incident. Concrete subclasses
 * ({@link Bird}, {@link Reptile}, {@link Mammal}, {@link Amphibian}) supply the type-specific
 * behaviour: how fragile the animal is, which skills and which standard equipment are needed.
 * Callers use these methods polymorphically and never need to test the concrete class.
 *
 * @author RGU ID 2522837
 */
public abstract class Animal {

    private final String species;

    protected Animal(String species) {
        this.species = (species == null || species.isBlank()) ? "Unknown" : species.trim();
    }

    /** @return the broad category of this animal */
    public abstract AnimalType getType();

    /** @return extra priority points (0-5) reflecting how vulnerable this kind of animal is */
    public abstract int vulnerabilityBonus();

    /** @return the skills always needed for this kind of animal (may be empty) */
    public abstract Set<RescueSkill> baseRequiredSkills();

    /** @return the equipment always needed to transport/handle this kind of animal safely */
    public abstract Set<Equipment> standardEquipment();

    public String getSpecies() {
        return species;
    }

    @Override
    public String toString() {
        return getType().getLabel() + " (" + species + ")";
    }
}
