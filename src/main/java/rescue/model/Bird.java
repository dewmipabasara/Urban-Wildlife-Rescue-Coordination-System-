package rescue.model;

import java.util.EnumSet;
import java.util.Set;

/**
 * Birds are fragile and stress easily, so they gain a vulnerability bonus of 4. No special handling skill is required, but a net is always needed.
 *
 * @author RGU ID 2522837
 */
public class Bird extends Animal {

    public Bird(String species) {
        super(species);
    }

    @Override
    public AnimalType getType() {
        return AnimalType.BIRD;
    }

    @Override
    public int vulnerabilityBonus() {
        return 4;
    }

    @Override
    public Set<RescueSkill> baseRequiredSkills() {
        return EnumSet.noneOf(RescueSkill.class);
    }

    @Override
    public Set<Equipment> standardEquipment() {
        return Set.of(Equipment.known("Net"));
    }
}
