# Urban Wildlife Rescue Coordination System

**RGU ID:** 2522837 | **Student:** [STUDENT NAME] | **Module:** CM2601 Object Oriented Development, 2026/27

A Java console application that helps a wildlife rescue organisation record incident reports, score their
urgency automatically, match them to suitable rescue teams and keep everything in CSV files.

## Requirements
* JDK 17 or newer (developed on JDK 21). No external libraries are needed to run the application.
* JUnit 4.13.2 and Hamcrest 1.3 are supplied in `lib/` for the tests only.

## Run
| Task | Linux / macOS | Windows |
|------|---------------|---------|
| Build | `./build.sh` | `build.bat` |
| Start the application | `./run.sh` | `run.bat` |
| Run all 71 tests | `./test.sh` | `test.bat` |

Manual commands: `javac -d out/main $(find src/main -name '*.java')` then `java -cp out/main rescue.Main`.
Options: `--data <folder>` (use another data folder), `--coordinator "<name>"`.
Run it from this folder so that `data/`, `logs/` and `reports/` are found.

## Quick tour (about two minutes)
1. Start the application. 6 teams and 13 incidents are loaded from `data/`.
2. **2** shows all incidents, most urgent first. **5** shows the teams and their workloads.
3. **1** reports a new incident (try `mammal`, `injured`, `A90 dual carriageway`, danger `yes`). The system gives
   it an ID, a priority score and category and lists the suitable teams.
4. **6** explains why each unsuitable team was rejected; **7** assigns a team (try the unavailable team `T05`
   to see the error handling).
5. **9** searches suitable teams for all pending incidents concurrently, then assigns most-urgent first.
6. **10** feeds 12 reports through a thread pool (two are invalid on purpose) and prints the worker thread names.
7. **11** writes a completed/pending report to `reports/`. Everything else is written to `logs/`.

## Packages
| Package | Responsibility |
|---------|----------------|
| `rescue.model` | Entities: `Animal` (abstract) with `Bird`, `Reptile`, `Mammal`, `Amphibian`; `Person` (abstract) with `Reporter`, `TeamMember`, `RescueCoordinator`; `RescueIncident`, `RescueTeam`, `Equipment`, enums |
| `rescue.service` | `IncidentManager` (controller), `PriorityCalculator` + `PriorityStrategy`, `TeamMatcher`, `ReportGenerator` |
| `rescue.io` | `FileManager` - CSV load/save with atomic writes |
| `rescue.exception` | Checked exception hierarchy rooted at `RescueException` |
| `rescue.util` | `InputValidator`, `CsvUtil`, `AppLogger` |
| `rescue.ui` | `ConsoleUI`, `SampleReports` |

## Priority rule
Score (max 100) = condition (injured 40, trapped 30, abandoned 20, displaced 15) + immediate danger 30
+ 3 per animal (max 15) + location risk (0-15, e.g. motorway/railway 15, river/road 12) + animal vulnerability (0-5).
Critical >= 70, High 50-69, Medium 30-49, Low < 30.

## Data files
`data/incidents.csv` and `data/teams.csv` (header row required; lists inside a cell are separated by `|`).
Bad rows are skipped with the line number and reason shown at start-up; the application never crashes on a bad file.
