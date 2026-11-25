package rescue.model;

import rescue.exception.InvalidPriorityException;

/**
 * Incident priority categories. Declaration order is significant: CRITICAL is the most urgent,
 * so {@link #ordinal()} can be used directly for ordering (lower ordinal = more urgent).
 *
 * @author RGU ID 2522837
 */
public enum Priority {
    CRITICAL("Critical", 70),
    HIGH("High", 50),
    MEDIUM("Medium", 30),
    LOW("Low", 0);

    /** Highest possible priority score. */
    public static final int MAX_SCORE = 100;

    private final String label;
    private final int minScore;

    Priority(String label, int minScore) {
        this.label = label;
        this.minScore = minScore;
    }

    public String getLabel() {
        return label;
    }

    /** @return the lowest score that falls in this category */
    public int getMinScore() {
        return minScore;
    }

    /**
     * Maps a numeric score (0-100) onto a category.
     *
     * @throws InvalidPriorityException if the score is outside 0-100
     */
    public static Priority fromScore(int score) throws InvalidPriorityException {
        if (score < 0 || score > MAX_SCORE) {
            throw new InvalidPriorityException("Priority score " + score + " is outside the range 0-" + MAX_SCORE);
        }
        for (Priority p : values()) {
            if (score >= p.minScore) {
                return p;
            }
        }
        return LOW;
    }

    /** @throws InvalidPriorityException if the text is not a known priority */
    public static Priority parse(String text) throws InvalidPriorityException {
        if (text == null || text.isBlank()) {
            throw new InvalidPriorityException("Priority is required (critical, high, medium or low)");
        }
        String key = text.trim().toUpperCase();
        for (Priority p : values()) {
            if (p.name().equals(key)) {
                return p;
            }
        }
        throw new InvalidPriorityException("Invalid priority '" + text.trim()
                + "'. Supported: critical, high, medium, low");
    }

    @Override
    public String toString() {
        return label;
    }
}
