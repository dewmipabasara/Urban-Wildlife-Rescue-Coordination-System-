package rescue.model;

import java.util.EnumSet;
import java.util.Set;

/**
 * Amphibians are sensitive to dehydration and usually found near water, so water-rescue skills and waders are required.
 *
 * @author RGU ID 2522837
 */
public class Amphibian extends Animal {

    public Amphibian(String species) {
        super(species);
    }

    @Override
    public AnimalType getType() {
        return AnimalType.AMPHIBIAN;
    }

    @Override
    public int vulnerabilityBonus() {
        return 4;
    }

    @Override
    public Set<RescueSkill> baseRequiredSkills() {
        return EnumSet.of(RescueSkill.WATER_RESCUE);
    }

    @Override
    public Set<Equipment> standardEquipment() {
        return Set.of(Equipment.known("Water waders"));
    }
}
