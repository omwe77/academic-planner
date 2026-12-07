# CampusFlow

An offline-first desktop academic organiser for university students. CampusFlow tracks
modules, coursework deadlines, priorities, estimated workload and study-task checklists,
all in a single Java Swing window with local CSV storage.

**Coursework:** CS5003NI Data Structures and Specialist Programming, Coursework 1
(individual, 30%). Built to the brief's mandatory technology requirements: Java, Swing
(`JFrame`) and Apache Ant.

**Current milestone:** Milestone 1 (Week 9) — Ant project, MVC, complete UI, CRUD with
full validation, and the five required data structures.

---

## What is implemented

| Area | Implemented |
|---|---|
| MVC architecture | Model / repository / service / controller / view packages with no UI imports in controllers |
| Swing UI | Home, Dashboard, Coursework list, Add/Edit dialog, Modules, Study Tasks, sidebar navigation, status bar |
| Module CRUD | Add, edit, delete, with duplicate-code prevention and "in use" protection |
| Coursework CRUD | Add, edit, delete, double-click to edit, advance status |
| Validation | Empty title, malformed date, out-of-range date, negative hours, non-numeric values, unknown module, duplicate module code |
| Exceptions | `NumberFormatException` and `IOException` handled explicitly with user-facing messages |
| Data structures | `ArrayList`, bounded `Queue`, `LinkedList`, `Stack` (undo/redo), `List` interface |
| Dashboard | Live totals, submitted, overdue, hours this week/month, completion %, recently-added feed, due-next-14-days table |
| Persistence | CSV in the user profile, atomic save, corrupt-file reporting |
| Undo / redo | Stack-based, covering add, edit, delete and status changes |
| Tests | 47 assertions in a dependency-free harness, run by `ant test` |

### Not implemented yet (Milestone 2, Week 11)

- Binary search by title and date (with duplicate handling)
- Linear search for partial matches across title, description and date
- Sort ascending/descending by due date and estimated hours
- Backup and CSV export
- Reports screen

Search and sorting are deliberately **absent**: the table's built-in row sorter is
switched off so that the assessed algorithms are written by hand in Milestone 2 rather
than silently replaced by a Swing feature.

---

## Requirements

- **JDK 17 or newer** (developed and tested on JDK 25.0.4.1)
- **Apache Ant 1.10.x**
- No third-party libraries, no database, no network access

`JAVA_HOME` is not required by the build; Ant uses the JDK that runs it.

---

## Build and run

From this directory:

```bash
ant clean       # remove build output
ant compile     # compile src into build/classes
ant test        # compile and run the test harness (writes docs/test-evidence)
ant jar         # build dist/CampusFlow.jar
ant run         # run the application from compiled classes
```

Run the packaged application:

```bash
java -jar dist/CampusFlow.jar
```

On Windows, if `ant` is not on your PATH, call it by full path, for example:

```bash
"C:/path/to/apache-ant-1.10.15/bin/ant.bat" jar
```

---

## Where your data lives

Records are stored **outside the project**, in:

```
<user home>/.campusflow/data.csv
```

On Windows that is `C:\Users\<you>\.campusflow\data.csv`. The file is written
atomically (temporary file then move) so a crash cannot leave it half-written. A
timestamped backup is not yet created; that arrives in Milestone 2 together with export.

Nothing in this repository contains real student records: `*.csv`, `data/` and
`.campusflow/` are ignored by Git.

---

## Project structure

```
CampusFlow/
├─ build.xml                  Ant build (clean, compile, jar, run, test)
├─ src/com/campusflow/
│  ├─ Main.java               entry point
│  ├─ model/                  Module, Coursework, StudyTask, Priority, Status, UndoAction
│  ├─ repository/             CourseworkRepository (ArrayList + Queue),
│  │                          ModuleRepository (List), StudyTaskRepository (LinkedList),
│  │                          UndoManager (Stack)
│  ├─ service/                ValidationService, CsvStore, PersistenceService, SeedData
│  ├─ controller/             AppContext, Module/Coursework/StudyTask/Dashboard controllers
│  ├─ view/                   MainFrame, HomePanel, DashboardPanel, CourseworkPanel,
│  │                          CourseworkFormDialog, ModulePanel, StudyTaskPanel, Theme
│  └─ util/                   DateUtils, IdGenerator, CsvUtils
├─ tests/com/campusflow/tests/TestRunner.java
└─ docs/
   ├─ requirements/           master plan (local only; not published)
   ├─ architecture/           layer and class diagrams
   ├─ wireframes/             low-fidelity screen wireframes
   ├─ screenshots/            genuine captures of the running application
   └─ test-evidence/          actual test run output and evidence register
```

---

## Data structures and why each is used

| Structure | Where | Reason |
|---|---|---|
| `ArrayList<Coursework>` | `CourseworkRepository.items` | Indexed primary collection: fast iteration for tables and, in M2, for sorting/searching |
| `Queue<Coursework>` (bounded, capacity 5) | `CourseworkRepository.recent` | "Recently added" feed must keep insertion order and drop the oldest (FIFO) |
| `LinkedList<StudyTask>` | `StudyTaskRepository.tasks` | Tasks are inserted and removed frequently and are never randomly indexed |
| `Stack<UndoAction>` (undo + redo) | `UndoManager` | Undo is inherently last-in-first-out |
| `List<T>` interface | Repository and controller fields | Depend on the abstraction rather than a concrete implementation |

---

## Testing

```bash
ant test
```

The harness prints one `PASS`/`FAIL` line per assertion and exits non-zero on failure,
so a broken build stops the Ant run. The latest real run is stored in
`docs/test-evidence/TEST_M1_unit_results.txt`, and the mapping from evidence to
requirements is in `docs/test-evidence/EVIDENCE_REGISTER.md`.

Coverage: validation rules, repository add/update/delete, queue bound and ordering,
duplicate module codes, module deletion protection, undo/redo, CSV quoting, a full CSV
round trip including commas and newlines, corrupt-file handling with a line number,
seed data, and dashboard figures.

---

## Screenshots

Real captures of the running application are in
`docs/screenshots/milestone-1/` (Home, Dashboard, Coursework, Modules, Study Tasks).

---

## Academic integrity and AI disclosure

This project was developed with AI assistance (the Freebuff coding agent) under student
direction for the CS5003NI coursework. The student must disclose that assistance in the
manner required by London Metropolitan University / Islington College policy, and must
be able to explain every class and algorithm in the viva. No coursework brief, lecture
material or personal document is published in this repository.
