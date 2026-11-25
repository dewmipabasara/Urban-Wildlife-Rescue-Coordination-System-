package rescue.service;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import rescue.exception.DuplicateIncidentException;
import rescue.exception.FileOperationException;
import rescue.exception.IncidentNotFoundException;
import rescue.exception.InvalidStatusTransitionException;
import rescue.exception.InvalidTeamException;
import rescue.exception.RescueException;
import rescue.exception.TeamNotFoundException;
import rescue.exception.TeamUnavailableException;
import rescue.io.FileManager;
import rescue.io.LoadResult;
import rescue.model.Animal;
import rescue.model.AnimalFactory;
import rescue.model.Condition;
import rescue.model.IncidentStatus;
import rescue.model.RescueCoordinator;
import rescue.model.RescueIncident;
import rescue.model.RescueTeam;
import rescue.model.Reporter;
import rescue.util.AppLogger;
import rescue.util.InputValidator;

/**
 * The application's central service ("controller"): it owns the incident and team collections and
 * coordinates validation, priority assessment, team matching, assignment and persistence.
 *
 * <p><b>Thread safety:</b> collections are {@link ConcurrentHashMap}s, IDs come from an {@link AtomicInteger},
 * assignment locks the incident and then uses the team's own atomic check, and file writes are serialised
 * inside {@link FileManager}. Lock order is always incident then team, so deadlock cannot occur.</p>
 *
 * @author RGU ID 2522837
 */
public class IncidentManager {

    private static final Logger LOG = AppLogger.get(IncidentManager.class);
    private static final Pattern ID_PATTERN = Pattern.compile("^INC-(\\d+)$", Pattern.CASE_INSENSITIVE);
    private static final int DEFAULT_THREADS = 4;

    private final Map<String, RescueIncident> incidents = new ConcurrentHashMap<>();
    private final Map<String, RescueTeam> teams = new ConcurrentHashMap<>();
    private final AtomicInteger idSequence = new AtomicInteger(0);

    private final FileManager fileManager;
    private final PriorityCalculator priorityCalculator;
    private final TeamMatcher teamMatcher;
    private final ReportGenerator reportGenerator = new ReportGenerator();

    public IncidentManager(FileManager fileManager) {
        this(fileManager, new PriorityCalculator(), new TeamMatcher());
    }

    public IncidentManager(FileManager fileManager, PriorityCalculator priorityCalculator, TeamMatcher teamMatcher) {
        this.fileManager = fileManager;
        this.priorityCalculator = priorityCalculator;
        this.teamMatcher = teamMatcher;
    }

    // ================================================================== loading

    /**
     * Loads teams and incidents from the CSV files and reconciles workloads (a team's current load is rebuilt
     * from the incidents that are assigned to it). Rejected rows are returned as warnings, not exceptions.
     *
     * @throws RescueException if a file is unreadable or its header is wrong
     */
    public LoadSummary loadData() throws RescueException {
        List<String> warnings = new ArrayList<>();

        LoadResult<RescueTeam> teamResult = fileManager.loadTeams();
        for (RescueTeam t : teamResult.getItems()) {
            teams.put(t.getTeamId().toLowerCase(), t);
        }
        warnings.addAll(teamResult.getErrors());

        LoadResult<RescueIncident> incidentResult = fileManager.loadIncidents();
        for (RescueIncident incident : incidentResult.getItems()) {
            try {
                addIncident(incident);
            } catch (DuplicateIncidentException e) {
                warnings.add(e.getMessage());
                continue;
            }
            reconcile(incident, warnings);
        }
        warnings.addAll(incidentResult.getErrors());
        LOG.info("Data loaded: " + teams.size() + " teams, " + incidents.size() + " incidents, "
                + warnings.size() + " warnings");
        return new LoadSummary(teams.size(), incidents.size(), warnings);
    }

    /** Re-attaches an assigned incident to its team, or returns it to pending if that is impossible. */
    private void reconcile(RescueIncident incident, List<String> warnings) {
        if (!incident.getStatus().holdsTeam()) {
            return;
        }
        RescueTeam team = teams.get(String.valueOf(incident.getAssignedTeamId()).toLowerCase());
        if (team == null) {
            warnings.add(incident.getIncidentId() + ": assigned team '" + incident.getAssignedTeamId()
                    + "' does not exist - returned to Pending Assignment");
            incident.restoreState(IncidentStatus.PENDING_ASSIGNMENT, null, null, null);
            return;
        }
        try {
            team.assignIncident(incident.getIncidentId());
        } catch (TeamUnavailableException e) {
            warnings.add(incident.getIncidentId() + ": " + e.getMessage() + " - returned to Pending Assignment");
            incident.restoreState(IncidentStatus.PENDING_ASSIGNMENT, null, null, null);
        }
    }

    // ================================================================== reporting

    /**
     * Validates a report, creates the incident with a unique ID, calculates its priority and saves it.
     *
     * @throws RescueException for any validation failure, or if the incident cannot be saved
     */
    public RescueIncident reportIncident(IncidentReport report) throws RescueException {
        RescueIncident incident = createIncident(report);
        persistIncidents();
        return incident;
    }

    /**
     * Processes many reports at the same time on a thread pool. Each report succeeds or fails independently;
     * the incidents file is written once when all workers have finished.
     *
     * @param threads number of worker threads (at least 1)
     * @return one outcome per report, in submission order
     * @throws RescueException if the file cannot be saved or the calling thread is interrupted
     */
    public List<ReportOutcome> reportConcurrently(List<IncidentReport> reports, int threads) throws RescueException {
        List<ReportOutcome> outcomes = new ArrayList<>();
        if (reports.isEmpty()) {
            return outcomes;
        }
        ExecutorService pool = Executors.newFixedThreadPool(Math.max(1, Math.min(threads, reports.size())));
        try {
            List<Future<ReportOutcome>> futures = new ArrayList<>();
            for (int i = 0; i < reports.size(); i++) {
                final int index = i;
                final IncidentReport report = reports.get(i);
                Callable<ReportOutcome> task = () -> {
                    String thread = Thread.currentThread().getName();
                    try {
                        return new ReportOutcome(index, createIncident(report), null, thread);
                    } catch (RescueException e) {
                        LOG.warning("Report " + index + " rejected: " + e.getMessage());
                        return new ReportOutcome(index, null, e.getMessage(), thread);
                    }
                };
                futures.add(pool.submit(task));
            }
            for (Future<ReportOutcome> f : futures) {
                outcomes.add(f.get());
            }
        } catch (ExecutionException e) {
            throw new RescueException("Batch processing failed: " + e.getCause(), e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RescueException("Batch processing was interrupted", e);
        } finally {
            pool.shutdownNow();
        }
        persistIncidents();
        return outcomes;
    }

    private RescueIncident createIncident(IncidentReport r) throws RescueException {
        Animal animal = AnimalFactory.create(r.animalType(), r.species());
        Condition condition = Condition.parse(r.condition());
        String location = InputValidator.requireLocation(r.location());
        int count = InputValidator.parsePositiveInt(r.animalCount(), "Number of animals", InputValidator.MAX_ANIMALS);
        boolean danger = InputValidator.parseYesNo(r.immediateDanger(), "Immediate danger");
        var special = InputValidator.parseEquipmentList(r.specialRequirements());
        Reporter reporter = new Reporter(r.reporterName(), InputValidator.requireContact(r.reporterContact()),
                r.staffReporter());

        RescueIncident incident = new RescueIncident(nextId(), animal, condition, location, count, danger, special,
                reporter, LocalDateTime.now());
        priorityCalculator.assess(incident);
        addIncident(incident);
        LOG.info("Reported " + incident);
        return incident;
    }

    private String nextId() {
        String id;
        do {
            id = String.format("INC-%04d", idSequence.incrementAndGet());
        } while (incidents.containsKey(id.toLowerCase()));
        return id;
    }

    /**
     * Adds an incident to the system.
     *
     * @throws DuplicateIncidentException if an incident with the same ID (ignoring case) already exists
     */
    public void addIncident(RescueIncident incident) throws DuplicateIncidentException {
        String key = incident.getIncidentId().toLowerCase();
        if (incidents.putIfAbsent(key, incident) != null) {
            throw new DuplicateIncidentException("Duplicate incident ID " + incident.getIncidentId());
        }
        Matcher m = ID_PATTERN.matcher(incident.getIncidentId());
        if (m.matches()) {
            int number = Integer.parseInt(m.group(1));
            idSequence.accumulateAndGet(number, Math::max);
        }
    }

    // ================================================================== teams

    /**
     * Registers a new rescue team and saves the teams file.
     *
     * @throws InvalidTeamException if a team with that ID already exists
     * @throws FileOperationException if the file cannot be written
     */
    public void registerTeam(RescueTeam team) throws InvalidTeamException, FileOperationException {
        if (teams.putIfAbsent(team.getTeamId().toLowerCase(), team) != null) {
            throw new InvalidTeamException("Team ID " + team.getTeamId() + " already exists");
        }
        LOG.info("Registered team " + team);
        persistTeams();
    }

    /**
     * Marks a team unavailable (or returns it to duty) and saves the teams file.
     *
     * @throws TeamNotFoundException if the team does not exist
     */
    public void setTeamUnavailable(String teamId, boolean unavailable) throws TeamNotFoundException, FileOperationException {
        getTeam(teamId).setUnavailable(unavailable);
        persistTeams();
    }

    // ================================================================== assignment

    /**
     * Assigns a team chosen by the coordinator after checking availability, animal category, skills and equipment.
     *
     * @throws RescueException one of {@link IncidentNotFoundException}, {@link TeamNotFoundException},
     *                         {@code TeamUnavailableException}, {@code TeamNotSuitableException},
     *                         {@code MissingEquipmentException}, {@link InvalidStatusTransitionException}
     *                         or {@link FileOperationException}
     */
    public void assignTeam(String incidentId, String teamId, RescueCoordinator coordinator) throws RescueException {
        assignWithoutSaving(getIncident(incidentId), getTeam(teamId), coordinator);
        persistAll();
    }

    private void assignWithoutSaving(RescueIncident incident, RescueTeam team, RescueCoordinator coordinator)
            throws RescueException {
        synchronized (incident) { // lock order: incident, then team
            if (incident.getStatus() != IncidentStatus.PENDING_ASSIGNMENT) {
                throw new InvalidStatusTransitionException(incident.getStatus().getLabel(), IncidentStatus.ASSIGNED.getLabel());
            }
            teamMatcher.verifyAssignable(incident, team);
            team.assignIncident(incident.getIncidentId()); // atomic capacity check - may still fail if another thread won
            try {
                incident.assignTo(team.getTeamId(), coordinator.getName());
            } catch (InvalidStatusTransitionException e) {
                team.releaseIncident(incident.getIncidentId());
                throw e;
            }
        }
        LOG.info(coordinator.getName() + " assigned " + team.getTeamId() + " to " + incident.getIncidentId());
    }

    /**
     * Changes an incident's status. Completing, cancelling or returning an incident to pending frees its team.
     *
     * @throws InvalidStatusTransitionException if the life-cycle does not allow the change
     */
    public void updateStatus(String incidentId, IncidentStatus newStatus) throws RescueException {
        RescueIncident incident = getIncident(incidentId);
        synchronized (incident) {
            String teamId = incident.getAssignedTeamId();
            incident.changeStatus(newStatus);
            if (teamId != null && !newStatus.holdsTeam()) {
                RescueTeam team = teams.get(teamId.toLowerCase());
                if (team != null) {
                    team.releaseIncident(incident.getIncidentId());
                }
            }
        }
        LOG.info("Status of " + incidentId + " changed to " + newStatus);
        persistAll();
    }

    // ================================================================== searching

    /** @return the suitable teams for one incident, best first */
    public List<TeamMatch> findSuitableTeams(String incidentId) throws IncidentNotFoundException {
        return teamMatcher.findSuitableTeams(getIncident(incidentId), teams.values());
    }

    /** @return the reasons a given team cannot take a given incident (empty if it can) */
    public List<String> explainUnsuitable(String incidentId, String teamId) throws RescueException {
        return teamMatcher.explainUnsuitable(getIncident(incidentId), getTeam(teamId));
    }

    /**
     * Searches suitable teams for every pending incident concurrently.
     *
     * @return map from incident ID to ranked matches, in priority order (Critical first)
     */
    public Map<String, List<TeamMatch>> searchPendingConcurrently() throws RescueException {
        return teamMatcher.searchForIncidents(getPendingIncidents(), teams.values(), DEFAULT_THREADS);
    }

    /**
     * Assigns the best available team to each pending incident in priority order. Searching is done
     * concurrently, assignment is sequential so that Critical incidents get first pick of limited teams.
     * An incident with no suitable team simply stays in Pending Assignment.
     *
     * @return one outcome per pending incident
     */
    public List<AssignmentOutcome> autoAssignPending(RescueCoordinator coordinator) throws RescueException {
        Map<String, List<TeamMatch>> candidates = searchPendingConcurrently();
        List<AssignmentOutcome> outcomes = new ArrayList<>();
        for (Map.Entry<String, List<TeamMatch>> entry : candidates.entrySet()) {
            RescueIncident incident = getIncident(entry.getKey());
            String assignedTo = null;
            for (TeamMatch match : entry.getValue()) {
                try {
                    assignWithoutSaving(incident, match.getTeam(), coordinator);
                    assignedTo = match.getTeam().getTeamId();
                    break;
                } catch (TeamUnavailableException e) {
                    // another incident took this team's last slot - try the next candidate
                    LOG.info(incident.getIncidentId() + ": " + e.getMessage() + ", trying next team");
                }
            }
            outcomes.add(assignedTo != null
                    ? new AssignmentOutcome(incident.getIncidentId(), assignedTo, "Assigned to " + assignedTo)
                    : new AssignmentOutcome(incident.getIncidentId(), null,
                    "No suitable team available - remains Pending Assignment"));
        }
        persistAll();
        return outcomes;
    }

    // ================================================================== queries

    /**
     * @throws IncidentNotFoundException if no incident has this ID
     */
    public RescueIncident getIncident(String incidentId) throws IncidentNotFoundException {
        RescueIncident incident = incidentId == null ? null : incidents.get(incidentId.trim().toLowerCase());
        if (incident == null) {
            throw new IncidentNotFoundException("No incident with ID '" + incidentId + "'");
        }
        return incident;
    }

    /**
     * @throws TeamNotFoundException if no team has this ID
     */
    public RescueTeam getTeam(String teamId) throws TeamNotFoundException {
        RescueTeam team = teamId == null ? null : teams.get(teamId.trim().toLowerCase());
        if (team == null) {
            throw new TeamNotFoundException("No team with ID '" + teamId + "'");
        }
        return team;
    }

    /** @return all incidents, most urgent first */
    public List<RescueIncident> getAllIncidents() {
        List<RescueIncident> list = new ArrayList<>(incidents.values());
        Collections.sort(list);
        return list;
    }

    /** @return incidents awaiting a team, most urgent first */
    public List<RescueIncident> getPendingIncidents() {
        return getAllIncidents().stream()
                .filter(i -> i.getStatus() == IncidentStatus.PENDING_ASSIGNMENT)
                .collect(Collectors.toList());
    }

    /** @return all teams sorted by ID */
    public List<RescueTeam> getAllTeams() {
        List<RescueTeam> list = new ArrayList<>(teams.values());
        list.sort(Comparator.comparing(RescueTeam::getTeamId));
        return list;
    }

    public Collection<RescueIncident> getIncidentView() {
        return Collections.unmodifiableCollection(incidents.values());
    }

    // ================================================================== persistence and reporting

    public void persistIncidents() throws FileOperationException {
        fileManager.saveIncidents(incidents.values());
    }

    public void persistTeams() throws FileOperationException {
        fileManager.saveTeams(teams.values());
    }

    public void persistAll() throws FileOperationException {
        persistIncidents();
        persistTeams();
    }

    /**
     * Writes the completed/pending incident report to a file.
     *
     * @return the path of the report
     * @throws FileOperationException if the report cannot be written
     */
    public Path generateReport() throws FileOperationException {
        String text = reportGenerator.generate(incidents.values(), teams.values(), LocalDateTime.now());
        return fileManager.writeReport(text);
    }

    /** @return the report text without writing a file (used for on-screen display and tests) */
    public String buildReportText() {
        return reportGenerator.generate(incidents.values(), teams.values(), LocalDateTime.now());
    }
}
