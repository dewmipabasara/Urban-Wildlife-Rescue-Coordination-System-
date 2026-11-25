package rescue.service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import rescue.exception.MissingEquipmentException;
import rescue.exception.RescueException;
import rescue.exception.TeamNotSuitableException;
import rescue.exception.TeamUnavailableException;
import rescue.model.Equipment;
import rescue.model.RescueIncident;
import rescue.model.RescueSkill;
import rescue.model.RescueTeam;
import rescue.util.AppLogger;

/**
 * Finds and ranks rescue teams for an incident.
 *
 * <p>A team is <i>suitable</i> if it (a) handles the animal category, (b) has every required skill,
 * (c) has every required item of equipment and (d) is available with spare capacity. Suitable teams
 * are ranked: up to 60 points for spare capacity (a less busy team scores higher) plus 25 divided by
 * the number of categories the team handles (specialists beat generalists).</p>
 *
 * @author RGU ID 2522837
 */
public class TeamMatcher {

    private static final Logger LOG = AppLogger.get(TeamMatcher.class);

    static final double WORKLOAD_WEIGHT = 60.0;
    static final double SPECIALISATION_WEIGHT = 25.0;

    /**
     * @return the reasons why the team cannot take the incident (empty list means it is suitable)
     */
    public List<String> explainUnsuitable(RescueIncident incident, RescueTeam team) {
        List<String> reasons = new ArrayList<>();
        if (!team.canAccept()) {
            reasons.add(team.getStatus().getLabel().equals("Unavailable")
                    ? "team is unavailable"
                    : "team is at its maximum workload (" + team.getWorkload() + "/" + team.getMaxSimultaneousIncidents() + ")");
        }
        if (!team.canHandle(incident.getAnimal().getType())) {
            reasons.add("does not handle " + incident.getAnimal().getType().getLabel().toLowerCase() + "s");
        }
        for (RescueSkill s : team.missingSkills(incident.getRequiredSkills())) {
            reasons.add("lacks skill: " + s.getDescription());
        }
        for (Equipment e : team.missingEquipment(incident.getRequiredEquipment())) {
            reasons.add("lacks equipment: " + e.getName());
        }
        return reasons;
    }

    /** @return true if the team satisfies every matching rule for the incident right now */
    public boolean isSuitable(RescueIncident incident, RescueTeam team) {
        return explainUnsuitable(incident, team).isEmpty();
    }

    /**
     * Scores a team that is already known to be suitable.
     */
    public double score(RescueTeam team) {
        double freeFraction = 1.0 - ((double) team.getWorkload() / team.getMaxSimultaneousIncidents());
        double specialisation = SPECIALISATION_WEIGHT / team.getCategories().size();
        return WORKLOAD_WEIGHT * freeFraction + specialisation;
    }

    /**
     * @return all suitable teams for the incident, best match first (empty if none - the incident then stays
     * in Pending Assignment)
     */
    public List<TeamMatch> findSuitableTeams(RescueIncident incident, Collection<RescueTeam> teams) {
        List<TeamMatch> matches = new ArrayList<>();
        for (RescueTeam team : teams) {
            if (isSuitable(incident, team)) {
                matches.add(new TeamMatch(team, score(team)));
            }
        }
        Collections.sort(matches);
        return matches;
    }

    /**
     * Checks that a coordinator's chosen team may be assigned. Order of checks: availability, animal
     * category, skills, equipment.
     *
     * @throws TeamUnavailableException  if the team is unavailable or full
     * @throws TeamNotSuitableException  if the team does not handle the animal type or lacks a required skill
     * @throws MissingEquipmentException if the team lacks required equipment
     */
    public void verifyAssignable(RescueIncident incident, RescueTeam team)
            throws TeamUnavailableException, TeamNotSuitableException, MissingEquipmentException {
        if (!team.canAccept()) {
            throw new TeamUnavailableException("Team " + team.getTeamId() + " cannot take " + incident.getIncidentId()
                    + ": " + (team.getStatus().getLabel().equals("Unavailable") ? "it is unavailable"
                    : "it is at its maximum workload"));
        }
        if (!team.canHandle(incident.getAnimal().getType())) {
            throw new TeamNotSuitableException("Team " + team.getTeamId() + " does not handle "
                    + incident.getAnimal().getType().getLabel().toLowerCase() + " incidents");
        }
        var missingSkills = team.missingSkills(incident.getRequiredSkills());
        if (!missingSkills.isEmpty()) {
            throw new TeamNotSuitableException("Team " + team.getTeamId() + " lacks required skill(s): "
                    + missingSkills.stream().map(RescueSkill::getDescription).collect(Collectors.joining(", ")));
        }
        var missingEquipment = team.missingEquipment(incident.getRequiredEquipment());
        if (!missingEquipment.isEmpty()) {
            List<String> names = missingEquipment.stream().map(Equipment::getName).collect(Collectors.toList());
            throw new MissingEquipmentException("Team " + team.getTeamId() + " lacks required equipment: "
                    + String.join(", ", names), names);
        }
    }

    /**
     * Searches for suitable teams for several incidents at once, one task per incident on a thread pool.
     * The map keeps the iteration order of {@code incidents}.
     *
     * @param threads size of the thread pool (at least 1)
     * @throws RescueException if a search fails or the calling thread is interrupted
     */
    public Map<String, List<TeamMatch>> searchForIncidents(Collection<RescueIncident> incidents,
                                                          Collection<RescueTeam> teams, int threads)
            throws RescueException {
        Map<String, List<TeamMatch>> results = new LinkedHashMap<>();
        if (incidents.isEmpty()) {
            return results;
        }
        ExecutorService pool = Executors.newFixedThreadPool(Math.max(1, Math.min(threads, incidents.size())));
        try {
            Map<String, Future<List<TeamMatch>>> futures = new LinkedHashMap<>();
            for (RescueIncident incident : incidents) {
                Callable<List<TeamMatch>> task = () -> {
                    List<TeamMatch> found = findSuitableTeams(incident, teams);
                    LOG.info("Searched teams for " + incident.getIncidentId() + ": " + found.size() + " suitable");
                    return found;
                };
                futures.put(incident.getIncidentId(), pool.submit(task));
            }
            for (Map.Entry<String, Future<List<TeamMatch>>> e : futures.entrySet()) {
                results.put(e.getKey(), e.getValue().get());
            }
            return results;
        } catch (ExecutionException e) {
            throw new RescueException("Team search failed: " + e.getCause(), e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RescueException("Team search was interrupted", e);
        } finally {
            pool.shutdownNow();
        }
    }
}
