package rescue.service;

import rescue.model.RescueTeam;

/**
 * A suitable team together with its suitability score (higher is better).
 *
 * @author RGU ID 2522837
 */
public class TeamMatch implements Comparable<TeamMatch> {

    private final RescueTeam team;
    private final double score;

    public TeamMatch(RescueTeam team, double score) {
        this.team = team;
        this.score = score;
    }

    public RescueTeam getTeam() {
        return team;
    }

    public double getScore() {
        return score;
    }

    /** Best match first; ties broken by team ID so results are deterministic. */
    @Override
    public int compareTo(TeamMatch other) {
        int byScore = Double.compare(other.score, score);
        return byScore != 0 ? byScore : team.getTeamId().compareTo(other.team.getTeamId());
    }

    @Override
    public String toString() {
        return team.getTeamId() + " (score " + String.format("%.1f", score) + ")";
    }
}
