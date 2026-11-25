package rescue.service;

import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import rescue.model.Priority;
import rescue.model.RescueIncident;

/**
 * Additive scoring rule, capped at 100:
 * <ul>
 *   <li>animal condition: injured 40, trapped 30, abandoned 20, displaced 15</li>
 *   <li>immediate danger: +30</li>
 *   <li>number of animals: 3 per animal, up to 15</li>
 *   <li>location/environmental risk: 0-15 depending on keywords in the location (roads, water, rail ...)</li>
 *   <li>animal vulnerability: 0-5, supplied polymorphically by the {@code Animal} subclass</li>
 * </ul>
 * Categories (see {@link Priority}): Critical 70+, High 50-69, Medium 30-49, Low below 30.
 *
 * @author RGU ID 2522837
 */
public class WeightedPriorityStrategy implements PriorityStrategy {

    static final int DANGER_POINTS = 30;
    static final int POINTS_PER_ANIMAL = 3;
    static final int MAX_COUNT_POINTS = 15;

    /** Keyword to risk points. Insertion order does not matter because the highest match wins. */
    private static final Map<String, Integer> LOCATION_RISK = new LinkedHashMap<>();

    static {
        LOCATION_RISK.put("motorway", 15);
        LOCATION_RISK.put("highway", 15);
        LOCATION_RISK.put("dual carriageway", 15);
        LOCATION_RISK.put("railway", 15);
        LOCATION_RISK.put("rail", 15);
        LOCATION_RISK.put("road", 12);
        LOCATION_RISK.put("junction", 12);
        LOCATION_RISK.put("roundabout", 12);
        LOCATION_RISK.put("bridge", 12);
        LOCATION_RISK.put("river", 12);
        LOCATION_RISK.put("canal", 12);
        LOCATION_RISK.put("lake", 12);
        LOCATION_RISK.put("pond", 12);
        LOCATION_RISK.put("harbour", 12);
        LOCATION_RISK.put("construction", 10);
        LOCATION_RISK.put("building site", 10);
        LOCATION_RISK.put("demolition", 10);
        LOCATION_RISK.put("roof", 8);
        LOCATION_RISK.put("chimney", 8);
        LOCATION_RISK.put("tree", 8);
        LOCATION_RISK.put("cliff", 8);
        LOCATION_RISK.put("drain", 8);
        LOCATION_RISK.put("sewer", 8);
    }

    @Override
    public int calculateScore(RescueIncident incident) {
        int score = incident.getCondition().getWeight();
        if (incident.isImmediateDanger()) {
            score += DANGER_POINTS;
        }
        score += Math.min(MAX_COUNT_POINTS, POINTS_PER_ANIMAL * incident.getAnimalCount());
        score += environmentalRisk(incident.getLocation());
        score += incident.getAnimal().vulnerabilityBonus();
        return Math.min(Priority.MAX_SCORE, score);
    }

    /**
     * @return risk points (0-15) for a location description; the highest-risk keyword found wins
     */
    public static int environmentalRisk(String location) {
        if (location == null) {
            return 0;
        }
        String text = location.toLowerCase(Locale.ROOT);
        Set<String> words = new HashSet<>(Arrays.asList(text.split("[^a-z]+")));
        int best = 0;
        for (Map.Entry<String, Integer> entry : LOCATION_RISK.entrySet()) {
            String key = entry.getKey();
            // whole-word match (so "Broadway" does not count as "road"); multi-word keys use substring match
            boolean found = key.contains(" ")
                    ? text.contains(key)
                    : words.contains(key) || words.contains(key + "s");
            if (found && entry.getValue() > best) {
                best = entry.getValue();
            }
        }
        return best;
    }
}
