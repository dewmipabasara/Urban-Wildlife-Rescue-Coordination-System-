package rescue;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Paths;

import rescue.exception.RescueException;
import rescue.io.FileManager;
import rescue.model.RescueCoordinator;
import rescue.service.IncidentManager;
import rescue.service.LoadSummary;
import rescue.ui.ConsoleUI;
import rescue.util.AppLogger;

/**
 * Entry point of the Urban Wildlife Rescue Coordination System.
 *
 * <pre>
 *   java -cp out/main rescue.Main                  interactive console menu, data in ./data
 *   java -cp out/main rescue.Main --data some/dir  use another data folder
 *   java -cp out/main rescue.Main --coordinator "Name"
 * </pre>
 *
 * @author RGU ID 2522837
 */
public final class 2Main {

    private static final String DEFAULT_COORDINATOR = "Morag Duncan";

    private Main() {
        // not instantiated
    }

    public static void main(String[] args) {
        Path dataDir = Paths.get("data");
        String coordinatorName = DEFAULT_COORDINATOR;
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("--data") && i + 1 < args.length) {
                dataDir = Paths.get(args[++i]);
            } else if (args[i].equals("--coordinator") && i + 1 < args.length) {
                coordinatorName = args[++i];
            } else if (args[i].equals("--help") || args[i].equals("-h")) {
                System.out.println("Usage: java -cp out/main rescue.Main [--data <folder>] [--coordinator <name>]");
                return;
            } else {
                System.err.println("Unknown or incomplete option: " + args[i] + " (use --help)");
                return;
            }
        }

        PrintStream out = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        AppLogger.configure(Paths.get("logs"));
        try {
            FileManager files = new FileManager(dataDir, Paths.get("reports"));
            IncidentManager manager = new IncidentManager(files);
            LoadSummary summary = manager.loadData();
            out.println("Loaded " + summary.teamsLoaded() + " team(s) and " + summary.incidentsLoaded()
                    + " incident(s) from " + dataDir.toAbsolutePath());
            if (!summary.warnings().isEmpty()) {
                out.println("Warning - " + summary.warnings().size() + " problem(s) found while loading (see log):");
                summary.warnings().forEach(w -> out.println("  - " + w));
            }
            RescueCoordinator coordinator = new RescueCoordinator(coordinatorName);
            BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
            new ConsoleUI(in, out, manager, coordinator).run();
        } catch (RescueException e) {
            out.println("The application could not start: " + e.getMessage());
            System.exit(1);
        }
    }
}
