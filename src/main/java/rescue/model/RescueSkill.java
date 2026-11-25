package rescue.model;

import rescue.exception.InvalidTeamException;

/**
 * Rescue skills a team can hold and an incident can require.
 *
 * @author RGU ID 2522837
 */
public enum RescueSkill {
    CLIMBING("Climbing / working at height"),
    TRAUMA_FIRST_AID("Trauma first aid"),
    ENTRAPMENT_RELEASE("Entrapment release"),
    NEONATAL_CARE("Neonatal / young animal care"),
    WATER_RESCUE("Water rescue"),
    SPECIALIST_HANDLING("Specialist (venomous / exotic) handling"),
    ROAD_RECOVERY("Road recovery");

    private final String description;

    RescueSkill(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }

    /** @throws InvalidTeamException if the text is not a known skill */
    public static RescueSkill parse(String text) throws InvalidTeamException {
        if (text == null || text.isBlank()) {
            throw new InvalidTeamException("Rescue skill must not be blank");
        }
        String key = text.trim().toUpperCase().replace(' ', '_');
        for (RescueSkill s : values()) {
            if (s.name().equals(key)) {
                return s;
            }
        }
        throw new InvalidTeamException("Unknown rescue skill '" + text.trim() + "'");
    }
}
