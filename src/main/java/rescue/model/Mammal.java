package rescue.model;

import java.util.EnumSet;
import java.util.Set;

/**
 * Mammals range from hedgehogs to foxes; an animal carrier is always required.
 *
 * @author RGU ID 2522837
 */
public class Mammal extends Animal {

    public Mammal(String species) {
        super(species);
    }

    @Override
    public AnimalType getType() {
        return AnimalType.MAMMAL;
    }

    @Override
    public int vulnerabilityBonus() {
        return 3;
    }

    @Override
    public Set<RescueSkill> baseRequiredSkills() {
        return EnumSet.noneOf(RescueSkill.class);
    }

    @Override
    public Set<Equipment> standardEquipment() {
        return Set.of(Equipment.known("Animal carrier"));
    }
}
