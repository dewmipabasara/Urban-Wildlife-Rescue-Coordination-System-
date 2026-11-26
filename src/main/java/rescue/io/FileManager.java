package rescue.io;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import rescue.exception.DuplicateIncidentException;
import rescue.exception.FileOperationException;
import rescue.exception.InvalidCsvDataException;
import rescue.exception.InvalidInputException;
import rescue.exception.InvalidTeamException;
import rescue.exception.RescueException;
import rescue.model.Animal;
import rescue.model.AnimalFactory;
import rescue.model.AnimalType;
import rescue.model.Condition;
import rescue.model.Equipment;
import rescue.model.IncidentStatus;
import rescue.model.Priority;
import rescue.model.RescueIncident;
import rescue.model.RescueSkill;
import rescue.model.RescueTeam;
import rescue.model.Reporter;
import rescue.model.TeamMember;
import rescue.model.TeamStatus;
import rescue.util.AppLogger;
import rescue.util.CsvUtil;
import rescue.util.InputValidator;

/**
 * All file input and output: loading incidents and teams from CSV, saving them back, and writing the
 * text report. Everything that can go wrong with a file is converted into a {@link FileOperationException}
 * or {@link InvalidCsvDataException} so the rest of the application never deals with raw
 * {@link IOException}s.
 *
 * <p><b>Integrity:</b> saves write to a temporary file first and then move it over the real file, so a
 * crash mid-write cannot leave a half-written CSV. Save methods are {@code synchronized} so threads
 * cannot interleave writes, and each save snapshots the data while holding that lock so the last
 * write on disk is always the newest state.</p>
 *
 * @author RGU ID 2522837
 */
public class FileManager {

    public static final String INCIDENTS_FILE = "incidents.csv";
    public static final String TEAMS_FILE = "teams.csv";

    static final List<String> INCIDENT_HEADER = List.of("incidentId", "reportedAt", "animalType", "species",
            "condition", "location", "animalCount", "immediateDanger", "specialRequirements", "reporterName",
            "reporterContact", "priorityScore", "priority", "status", "assignedTeamId", "assignedBy", "completedAt");

    static final List<String> TEAM_HEADER = List.of("teamId", "members", "animalCategories", "skills",
            "equipment", "status", "maxIncidents");

    private static final Logger LOG = AppLogger.get(FileManager.class);
    private static final DateTimeFormatter REPORT_STAMP = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");
    private static final String LIST_SEPARATOR = "|";

    private final Path dataDir;
    private final Path reportDir;
    private final Object writeLock = new Object();

    public FileManager(Path dataDir, Path reportDir) {
        this.dataDir = dataDir;
        this.reportDir = reportDir;
    }

    public Path getDataDir() {
        return dataDir;
    }

    // ================================================================== loading

    /**
     * Loads incidents from {@code incidents.csv}. A file that does not exist yet is treated as "no incidents".
     * Bad rows are skipped and reported in the result.
     *
     * @throws FileOperationException  if the file exists but cannot be read
     * @throws InvalidCsvDataException if the header row is missing or wrong
     */
    public LoadResult<RescueIncident> loadIncidents() throws FileOperationException, InvalidCsvDataException {
        Path file = dataDir.resolve(INCIDENTS_FILE);
        LoadResult<RescueIncident> result = new LoadResult<>();
        if (!Files.exists(file)) {
            LOG.warning("Incident file not found, starting with no incidents: " + file);
            return result;
        }
        List<String> lines = readLines(file);
        Set<String> seenIds = new HashSet<>();
        forEachDataRow(lines, INCIDENT_HEADER, file, (cols, lineNo) -> {
            try {
                RescueIncident incident = parseIncident(cols);
                if (!seenIds.add(incident.getIncidentId().toLowerCase())) {
                    throw new DuplicateIncidentException("Duplicate incident ID " + incident.getIncidentId());
                }
                result.addItem(incident);
            } catch (RescueException e) {
                reject(result, lineNo, e);
            }
        }, result);
        LOG.info("Loaded " + result.getItems().size() + " incidents (" + result.getErrors().size() + " rejected)");
        return result;
    }

    /**
     * Loads rescue teams from {@code teams.csv}. Bad rows are skipped and reported in the result.
     *
     * @throws FileOperationException  if the file is missing or cannot be read
     * @throws InvalidCsvDataException if the header row is missing or wrong
     */
    public LoadResult<RescueTeam> loadTeams() throws FileOperationException, InvalidCsvDataException {
        Path file = dataDir.resolve(TEAMS_FILE);
        LoadResult<RescueTeam> result = new LoadResult<>();
        List<String> lines = readLines(file);
        Set<String> seenIds = new HashSet<>();
        forEachDataRow(lines, TEAM_HEADER, file, (cols, lineNo) -> {
            try {
                RescueTeam team = parseTeam(cols);
                if (!seenIds.add(team.getTeamId().toLowerCase())) {
                    throw new InvalidTeamException("Duplicate team ID " + team.getTeamId());
                }
                result.addItem(team);
            } catch (RescueException e) {
                reject(result, lineNo, e);
            }
        }, result);
        LOG.info("Loaded " + result.getItems().size() + " teams (" + result.getErrors().size() + " rejected)");
        return result;
    }

    private interface RowHandler {
        void handle(List<String> columns, int lineNumber);
    }

    private void forEachDataRow(List<String> lines, List<String> expectedHeader, Path file, RowHandler handler,
                                LoadResult<?> result) throws InvalidCsvDataException {
        if (lines.isEmpty() || lines.get(0).isBlank()) {
            throw new InvalidCsvDataException(file.getFileName() + " is empty (header row missing)", 1);
        }
        List<String> header = CsvUtil.parseLine(stripBom(lines.get(0)), 1);
        if (!header.stream().map(String::trim).collect(Collectors.toList()).equals(expectedHeader)) {
            throw new InvalidCsvDataException(file.getFileName() + " has an unexpected header. Expected: "
                    + String.join(",", expectedHeader), 1);
        }
        for (int i = 1; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.isBlank()) {
                continue;
            }
            int lineNo = i + 1;
            try {
                List<String> cols = CsvUtil.parseLine(line, lineNo);
                if (cols.size() != expectedHeader.size()) {
                    throw new InvalidCsvDataException("expected " + expectedHeader.size() + " columns but found "
                            + cols.size(), lineNo);
                }
                handler.handle(cols, lineNo);
            } catch (InvalidCsvDataException e) {
                result.addError(file.getFileName() + " - " + e.getMessage());
            }
        }
    }

    private void reject(LoadResult<?> result, int lineNo, RescueException e) {
        String message = "Line " + lineNo + ": " + e.getMessage();
        LOG.warning("Rejected CSV row - " + message);
        result.addError(message);
    }

    private RescueIncident parseIncident(List<String> c) throws RescueException {
        LocalDateTime reportedAt = InputValidator.parseDateTime(c.get(1), "reportedAt");
        Animal animal = AnimalFactory.create(c.get(2), c.get(3));
        Condition condition = Condition.parse(c.get(4));
        int count = InputValidator.parsePositiveInt(c.get(6), "animalCount", InputValidator.MAX_ANIMALS);
        boolean danger = InputValidator.parseYesNo(c.get(7), "immediateDanger");
        Set<Equipment> special = InputValidator.parseEquipmentList(c.get(8));
        Reporter reporter = new Reporter(c.get(9), c.get(10));
        RescueIncident incident = new RescueIncident(c.get(0), animal, condition, c.get(5), count, danger,
                special, reporter, reportedAt);

        int score;
        try {
            score = Integer.parseInt(c.get(11).trim());
        } catch (NumberFormatException e) {
            throw new rescue.exception.InvalidPriorityException("Priority score '" + c.get(11) + "' is not a number");
        }
        incident.restorePriority(score, Priority.parse(c.get(12)));

        IncidentStatus status = IncidentStatus.parse(c.get(13));
        String teamId = c.get(14);
        if (status.holdsTeam() && teamId.isBlank()) {
            throw new InvalidCsvDataException("status " + status.getLabel() + " requires an assignedTeamId", 0);
        }
        LocalDateTime completed = c.get(16).isBlank() ? null : InputValidator.parseDateTime(c.get(16), "completedAt");
        incident.restoreState(status, teamId, c.get(15), completed);
        return incident;
    }

    private RescueTeam parseTeam(List<String> c) throws RescueException {
        List<TeamMember> members = new ArrayList<>();
        for (String m : splitList(c.get(1))) {
            String[] parts = m.split(":", 2);
            members.add(new TeamMember(parts[0], parts.length > 1 ? parts[1] : null));
        }
        Set<AnimalType> categories = EnumSet.noneOf(AnimalType.class);
        for (String s : splitList(c.get(2))) {
            categories.add(AnimalType.parse(s));
        }
        Set<RescueSkill> skills = EnumSet.noneOf(RescueSkill.class);
        for (String s : splitList(c.get(3))) {
            skills.add(RescueSkill.parse(s));
        }
        Set<Equipment> equipment = new LinkedHashSet<>();
        for (String s : splitList(c.get(4))) {
            equipment.add(Equipment.of(s));
        }
        TeamStatus status = TeamStatus.parse(c.get(5));
        int max;
        try {
            max = Integer.parseInt(c.get(6).trim());
        } catch (NumberFormatException e) {
            throw new InvalidTeamException("Team " + c.get(0) + ": maxIncidents '" + c.get(6) + "' is not a number");
        }
        return new RescueTeam(c.get(0), members, categories, skills, equipment, status, max);
    }

    private static List<String> splitList(String value) {
        List<String> out = new ArrayList<>();
        if (value == null || value.isBlank()) {
            return out;
        }
        for (String part : value.split("\\|")) {
            if (!part.isBlank()) {
                out.add(part.trim());
            }
        }
        return out;
    }

    private static String stripBom(String s) {
        return s.startsWith("﻿") ? s.substring(1) : s;
    }

    private List<String> readLines(Path file) throws FileOperationException {
        try {
            return Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (java.nio.file.NoSuchFileException e) {
            throw new FileOperationException("File not found: " + file, e);
        } catch (IOException e) {
            throw new FileOperationException("Could not read " + file + ": " + e.getMessage(), e);
        }
    }

    // ================================================================== saving

    /**
     * Writes all incidents to {@code incidents.csv}, replacing the previous contents atomically.
     *
     * @throws FileOperationException if the file cannot be written
     */
    public void saveIncidents(Collection<RescueIncident> incidents) throws FileOperationException {
        // The snapshot is taken INSIDE the write lock: otherwise a thread holding an older snapshot could write
        // last and silently overwrite a newer file (a lost update).
        synchronized (writeLock) {
            List<String> lines = new ArrayList<>();
            lines.add(CsvUtil.join(INCIDENT_HEADER));
            incidents.stream()
                    .sorted(Comparator.comparing(RescueIncident::getIncidentId))
                    .forEach(i -> lines.add(CsvUtil.join(incidentToFields(i))));
            writeAtomically(dataDir.resolve(INCIDENTS_FILE), lines);
            LOG.info("Saved " + (lines.size() - 1) + " incidents");
        }
    }

    /**
     * Writes all teams to {@code teams.csv}, replacing the previous contents atomically.
     *
     * @throws FileOperationException if the file cannot be written
     */
    public void saveTeams(Collection<RescueTeam> teams) throws FileOperationException {
        synchronized (writeLock) { // snapshot inside the lock, as for incidents
            List<String> lines = new ArrayList<>();
            lines.add(CsvUtil.join(TEAM_HEADER));
            teams.stream()
                    .sorted(Comparator.comparing(RescueTeam::getTeamId))
                    .forEach(t -> lines.add(CsvUtil.join(teamToFields(t))));
            writeAtomically(dataDir.resolve(TEAMS_FILE), lines);
            LOG.info("Saved " + (lines.size() - 1) + " teams");
        }
    }

    /**
     * Writes the text report to a time-stamped file in the report directory.
     *
     * @return the path of the report file
     * @throws FileOperationException if the report cannot be written
     */
    public Path writeReport(String content) throws FileOperationException {
        Path target = reportDir.resolve("rescue_report_" + LocalDateTime.now().format(REPORT_STAMP) + ".txt");
        synchronized (writeLock) {
            try {
                Files.createDirectories(reportDir);
                Files.writeString(target, content, StandardCharsets.UTF_8);
            } catch (IOException e) {
                throw new FileOperationException("Could not write report " + target + ": " + e.getMessage(), e);
            }
        }
        LOG.info("Report written to " + target);
        return target;
    }

    private void writeAtomically(Path target, List<String> lines) throws FileOperationException {
        synchronized (writeLock) {
            Path temp = target.resolveSibling(target.getFileName() + ".tmp");
            try {
                Files.createDirectories(target.getParent() == null ? Path.of(".") : target.getParent());
                Files.write(temp, lines, StandardCharsets.UTF_8);
                try {
                    Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException e) {
                    Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (IOException e) {
                try {
                    Files.deleteIfExists(temp);
                } catch (IOException ignored) {
                    // best effort clean-up; the original error is the one worth reporting
                }
                throw new FileOperationException("Could not write " + target + ": " + e.getMessage(), e);
            }
        }
    }

    private static List<String> incidentToFields(RescueIncident i) {
        List<String> f = new ArrayList<>();
        f.add(i.getIncidentId());
        f.add(i.getReportedAt().toString());
        f.add(i.getAnimal().getType().name());
        f.add(i.getAnimal().getSpecies());
        f.add(i.getCondition().name());
        f.add(i.getLocation());
        f.add(String.valueOf(i.getAnimalCount()));
        f.add(i.isImmediateDanger() ? "Yes" : "No");
        f.add(i.getSpecialRequirements().stream().map(Equipment::getName).collect(Collectors.joining(LIST_SEPARATOR)));
        f.add(i.getReporter().getName());
        f.add(i.getReporter().getContact());
        f.add(String.valueOf(i.getPriorityScore()));
        f.add(i.getPriority().name());
        f.add(i.getStatus().name());
        f.add(i.getAssignedTeamId() == null ? "" : i.getAssignedTeamId());
        f.add(i.getAssignedBy() == null ? "" : i.getAssignedBy());
        f.add(i.getCompletedAt() == null ? "" : i.getCompletedAt().toString());
        return f;
    }

    private static List<String> teamToFields(RescueTeam t) {
        List<String> f = new ArrayList<>();
        f.add(t.getTeamId());
        f.add(t.getMembers().stream().map(m -> m.getName() + ":" + m.getRole()).collect(Collectors.joining(LIST_SEPARATOR)));
        f.add(t.getCategories().stream().map(AnimalType::name).collect(Collectors.joining(LIST_SEPARATOR)));
        f.add(t.getSkills().stream().map(RescueSkill::name).collect(Collectors.joining(LIST_SEPARATOR)));
        f.add(t.getEquipment().stream().map(Equipment::getName).collect(Collectors.joining(LIST_SEPARATOR)));
        f.add(t.getStatus().name());
        f.add(String.valueOf(t.getMaxSimultaneousIncidents()));
        return f;
    }
}
