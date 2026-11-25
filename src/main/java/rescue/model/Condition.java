package rescue.model;

import rescue.exception.InvalidInputException;

/**
 * The reported condition of the animal(s). Each condition carries a priority weight and
 * (optionally) a rescue skill that is needed to deal with it.
 *
 * @author RGU ID 2522837
 */
public enum Condition {
    INJURED("Injured", 40, RescueSkill.TRAUMA_FIRST_AID),
    TRAPPED("Trapped", 30, RescueSkill.ENTRAPMENT_RELEASE),
    ABANDONED("Abandoned", 20, RescueSkill.NEONATAL_CARE),
    DISPLACED("Displaced", 15, null);

    private final String label;
    private final int weight;
    private final RescueSkill requiredSkill;

    Condition(String label, int weight, RescueSkill requiredSkill) {
        this.label = label;
        this.weight = weight;
        this.requiredSkill = requiredSkill;
    }

    public String getLabel() {
        return label;
    }

    /** @return the contribution of this condition to the priority score */
    public int getWeight() {
        return weight;
    }

    /** @return the skill needed for this condition, or null if none is specifically required */
    public RescueSkill getRequiredSkill() {
        return requiredSkill;
    }

    /** @throws InvalidInputException if the text is not a known condition */
    public static Condition parse(String text) throws InvalidInputException {
        if (text == null || text.isBlank()) {
            throw new InvalidInputException("Condition is required (injured, trapped, displaced or abandoned)");
        }
        String key = text.trim().toUpperCase();
        for (Condition c : values()) {
            if (c.name().equals(key)) {
                return c;
            }
        }
        throw new InvalidInputException("Invalid condition '" + text.trim()
                + "'. Supported: injured, trapped, displaced, abandoned");
    }

    @Override
    public String toString() {
        return label;
    }
}
