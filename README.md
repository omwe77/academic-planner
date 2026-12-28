# Academic Planner

An offline-first desktop academic management application built with **Java**, **Swing (`JFrame`)**, and **Apache Ant** for university teachers/administrators and students (CS5003NI Data Structures and Specialist Programming).

---

## Roles & Features

### Teacher / Admin
- **Separate Sign In & Controlled Local Setup:** One-time local administrator setup (disabled once an admin account exists; no public admin registration).
- **Admin Dashboard:** Live repository metrics (clickable KPI cards), interactive *Coursework Progress by Module* stacked bar chart (click-to-filter), interactive *Upcoming Assessments* grouped bar chart (`Next 4 Weeks` / `Next 8 Weeks`), bounded FIFO `Queue` *Recently added* feed, and *Due next 14 days* table.
- **Modules CRUD:** Add, edit, and delete modules with duplicate-code prevention, code rename cascading, and deletion guards across coursework, teaching schedules, and examinations.
- **Teaching Timetable CRUD:** Weekly session management with end-after-start validation, room/class overlap conflict detection, filtering, and Merge Sort.
- **Coursework Definitions CRUD:** Create, edit, and delete shared coursework assignments with priority, due date validation, `NumberFormatException` handling, and `Stack`-based undo/redo.
- **Examination Schedule CRUD:** Exam date/time/venue management with overlap conflict detection, countdown status, filtering, and Merge Sort.
- **Reports & Export:** Module workload charts, completion breakdown table, and CSV summary export.

### Student
- **Separate Sign In & Student Registration:** Public registration always creates `Role.STUDENT` accounts with salted `PBKDF2WithHmacSHA256` password hashing.
- **Student Dashboard:** Personal completion KPIs, interactive *My Coursework Status* doughnut chart (click-to-filter), interactive *Remaining Hours by Module* bar chart (click-to-search), and upcoming deadlines.
- **My Coursework:** Read-only shared assignment definitions (with full detail view), personal `CourseworkProgress` status tracking isolated per student, plus **Linear Search**, **Binary Search**, and **Merge Sort**.
- **My Timetable & Examinations:** Read-only views with filtering, Merge Sort, and exam day countdowns.
- **Study Tasks:** `LinkedList`-backed personal study-task checklists (add, edit, toggle complete, delete with confirmation, undo/redo) isolated per student.
- **My Progress:** Personal module completion charts and CSV export.

---

## Data Structures & Algorithms

| Component | Where Used | Purpose |
|---|---|---|
| `ArrayList` | `CourseworkRepository`, `ModuleRepository`, `UserRepository`, `TeachingScheduleRepository`, `ExamScheduleRepository`, `CourseworkProgressRepository` | Indexed primary storage for table models, Merge Sort, and Binary Search |
| `List` interface | Repository APIs & controllers | Program to the collection abstraction |
| `Queue` (`ArrayDeque`, capacity 5) | `CourseworkRepository.recent` | FIFO bounded buffer for the dashboard *Recently added* feed |
| `LinkedList` | `StudyTaskRepository.tasks` | Efficient insertion/deletion at arbitrary positions for checklist items and undo restoration |
| `Stack` | `UndoManager` (`undoStack`, `redoStack`) | LIFO undo and redo across CRUD and status actions |
| **Merge Sort** | `SearchSortService.mergeSort` | Hand-implemented stable $O(n \log n)$ sort (ascending/descending by Due Date, Estimated Hours, or Title; also used on Timetable & Exams) |
| **Binary Search** | `SearchSortService.binarySearchByTitle`, `binarySearchByDate` | Hand-implemented $O(\log n)$ exact lookup on an already-sorted list (plus duplicate range expansion); `isSorted()` is a separate helper, and UI sort + search via Merge Sort is $O(n \log n)$ end-to-end |
| **Linear Search** | `SearchSortService.linearSearchCoursework` | Hand-implemented $O(n)$ case-insensitive partial match across title, description, and formatted due date (`yyyy-MM-dd`) |

*(Domain note: The coursework brief's example scenario mentions sorting by expense amount and due date; since the brief prohibits implementing the Personal Expenses Management System, Academic Planner adapts numeric sorting to `estimatedHours` alongside `dueDate` and `title`.)*

---

## Requirements

- **JDK 17 or newer** (compiled with `--release 17`, tested on JDK 25.0.4.1)
- **Apache Ant 1.10.x** (must be installed separately and available on `PATH` or invoked by full path)
- No external libraries, database server, or network access required

---

## Build, Test & Run

From the repository root:

```bash
ant clean       # remove build/ and dist/
ant compile     # compile src/ into build/classes
ant test        # compile and run the test harness in headless mode (202 assertions across 24 groups; 204 in desktop GUI mode)
ant jar         # package dist/AcademicPlanner.jar
ant run         # run Academic Planner from compiled classes
```

Run the packaged JAR directly:

```bash
java -jar dist/AcademicPlanner.jar
```

On Windows, you can also run `run.bat` after `ant jar`.

---

## Local Persistence

Application data is stored outside the repository at:

```text
<user home>/.academicplanner/data.csv
```

Writes use a temporary file followed by atomic move (with safe replace fallback on cloud-synced folders), and malformed lines raise `IOException` reporting the exact line number.

---

## Known Limitations

- Single-user local CSV storage: concurrent multi-PC writes to the same file are not supported.
- Local file integrity: PBKDF2 hashing protects stored credentials from casual inspection, but a user with local filesystem access can modify their own `data.csv`.
- No dedicated `AcademicClass` entity/enrollment table yet: class cohorts are stored as validated class labels (`className`) on teaching schedules and examinations.
- Undo history (`Stack`) is in-memory per session and resets on sign-out or restart.

---

## Academic Integrity

Developed for CS5003NI Coursework 1 with AI coding assistance disclosed in the accompanying coursework report. All source code, algorithms, and data structures are structured for full viva walkthrough and explanation.
