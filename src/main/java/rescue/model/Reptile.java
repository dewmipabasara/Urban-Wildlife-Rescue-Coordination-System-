package rescue.model;

import java.util.EnumSet;
import java.util.Set;

/**
 * Reptiles are hardy but can be venomous or exotic, so specialist handling skills and snake tongs are always required.
 *
 * @author RGU ID 2522837
 */
public class Reptile extends Animal {

    public Reptile(String species) {
        super(species);
    }

    @Override
    public AnimalType getType() {
        return AnimalType.REPTILE;
    }

    @Override
    public int vulnerabilityBonus() {
        return 2;
    }

    @Override
    public Set<RescueSkill> baseRequiredSkills() {
        return EnumSet.of(RescueSkill.SPECIALIST_HANDLING);
    }

    @Override
    public Set<Equipment> standardEquipment() {
        return Set.of(Equipment.known("Snake tongs"));
    }
}
