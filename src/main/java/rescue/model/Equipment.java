package rescue.model;

import java.util.Locale;
import java.util.Objects;

import rescue.exception.InvalidInputException;

/**
 * An item of rescue equipment (for example "Ladder" or "Animal carrier").
 * Equality is case-insensitive on the name, so "ladder" and "Ladder" are the same item.
 * Instances are immutable.
 *
 * @author RGU ID 2522837
 */
public final class Equipment {

    private final String name;

    private Equipment(String name) {
        this.name = name;
    }

    /**
     * Creates an equipment item.
     *
     * @throws InvalidInputException if the name is blank
     */
    public static Equipment of(String name) throws InvalidInputException {
        if (name == null || name.isBlank()) {
            throw new InvalidInputException("Equipment name must not be blank");
        }
        return new Equipment(name.trim().replaceAll("\\s+", " "));
    }

    /**
     * Creates an item from a literal that is known to be valid (such as the standard-equipment
     * constants used by the animal classes), avoiding a checked exception at the call site.
     *
     * @throws IllegalArgumentException if the literal is blank (a programming error)
     */
    static Equipment known(String name) {
        try {
            return of(name);
        } catch (InvalidInputException e) {
            throw new IllegalArgumentException(e.getMessage(), e);
        }
    }

    public String getName() {
        return name;
    }

    /**
     * Some equipment can only be used safely by people with a matching skill
     * (for example climbing gear needs climbing skills).
     *
     * @return the skill implied by this equipment, or null if none
     */
    public RescueSkill impliedSkill() {
        String n = name.toLowerCase(Locale.ROOT);
        if (n.contains("climb") || n.contains("ladder") || n.contains("harness")) {
            return RescueSkill.CLIMBING;
        }
        return null;
    }

    private String key() {
        return name.toLowerCase(Locale.ROOT);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Equipment)) {
            return false;
        }
        return key().equals(((Equipment) o).key());
    }

    @Override
    public int hashCode() {
        return Objects.hash(key());
    }

    @Override
    public String toString() {
        return name;
    }
}
