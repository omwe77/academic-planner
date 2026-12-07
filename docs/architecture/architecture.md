# CampusFlow — Architecture (Milestone 1)

## 1. Layers

CampusFlow uses Model–View–Controller in the form the brief describes (page 5): the model
holds the data, the view is built with `JFrame`, and controllers coordinate CRUD between
them.

```
view  ──calls──▶  controller  ──calls──▶  service  ──uses──▶  repository  ──owns──▶  model
 │                    │                     │                    │
 │                    └─────────────────────┴────────────────────┘
 └── implements AppListener, refreshed by controllers (no controller imports Swing)
```

| Package | Responsibility | Depends on |
|---|---|---|
| `com.campusflow.model` | Plain records and enums | nothing |
| `com.campusflow.repository` | Owns the collections; the assessed data structures | model |
| `com.campusflow.service` | Validation, CSV reading/writing, seed data | model, repository |
| `com.campusflow.controller` | Use cases: validate → mutate → persist → notify | model, repository, service |
| `com.campusflow.view` | Swing screens, dialogs, theme tokens | controller, model |
| `com.campusflow.util` | Date, id and CSV helpers | nothing |

The dependency arrow only ever points downward. Controllers never import `javax.swing`;
they report outcomes through the `AppListener` interface, which `MainFrame` implements.

## 2. Class diagram

```mermaid
classDiagram
    class Main { +main(String[]) }

    class MainFrame {
        -CardLayout cards
        +showScreen(String)
        +refreshAll()
        +dataChanged(String)
        +error(String)
    }
    class HomePanel
    class DashboardPanel
    class CourseworkPanel
    class CourseworkFormDialog
    class ModulePanel
    class StudyTaskPanel
    class Theme

    class Module { -code: String; -name: String; -credits: int }
    class Coursework {
        -id: String
        -title: String
        -description: String
        -moduleCode: String
        -dueDate: LocalDate
        -estimatedHours: double
        -priority: Priority
        -status: Status
        -createdAt: LocalDateTime
        +isOverdue(): boolean
        +copy(): Coursework
    }
    class StudyTask { -id; -courseworkId; -title; -done }
    class Priority { <<enumeration>> LOW MEDIUM HIGH }
    class Status { <<enumeration>> NOT_STARTED IN_PROGRESS SUBMITTED }
    class UndoAction { -description; +undo(); +redo() }

    class CourseworkRepository {
        -List~Coursework~ items
        -Queue~Coursework~ recent
        +add(Coursework)
        +update(Coursework): boolean
        +delete(String): Coursework
        +getRecentNewestFirst(): List
    }
    class ModuleRepository { -List~Module~ modules }
    class StudyTaskRepository { -LinkedList~StudyTask~ tasks }
    class UndoManager { -Stack~UndoAction~ undo; -Stack~UndoAction~ redo }

    class ValidationService { +validateCoursework(...); +validateModule(...); +validateTask(...) }
    class CsvStore { +load(): Snapshot; +save(...) }
    class PersistenceService { +loadInto(...); +save(...) }
    class SeedData { +coursework(): List }

    class ModuleController { +add(); +update(); +delete() }
    class CourseworkController { +add(); +update(); +delete(); +advanceStatus(); +undo(); +redo() }
    class StudyTaskController { +add(); +toggle(); +delete() }
    class DashboardController { +totalRecords(); +upcoming(days); +hoursThisWeek() }

    Main --> MainFrame
    MainFrame --> HomePanel
    MainFrame --> DashboardPanel
    MainFrame --> CourseworkPanel
    MainFrame --> ModulePanel
    MainFrame --> StudyTaskPanel
    CourseworkPanel --> CourseworkFormDialog
    MainFrame --> ModuleController
    MainFrame --> CourseworkController
    MainFrame --> StudyTaskController
    ModulePanel --> ModuleController
    CourseworkPanel --> CourseworkController
    StudyTaskPanel --> StudyTaskController
    DashboardPanel --> DashboardController

    CourseworkController --> CourseworkRepository
    CourseworkController --> ValidationService
    CourseworkController --> PersistenceService
    CourseworkController --> UndoManager
    ModuleController --> ModuleRepository
    ModuleController --> ValidationService
    StudyTaskController --> StudyTaskRepository
    DashboardController --> CourseworkRepository

    CourseworkRepository --> Coursework
    CourseworkRepository --> UndoAction
    StudyTaskRepository --> StudyTask
    Module "1" --> "0..*" Coursework : categorises
    Coursework "1" --> "0..*" StudyTask : has
    Coursework --> Priority
    Coursework --> Status
    UndoManager --> UndoAction
```

## 3. Sequence: adding coursework

```
User fills the dialog
  │
CourseworkFormDialog.attemptSave()
  │  calls CourseworkController.add(title, description, moduleCode, dueDateText, hoursText)
  │
  ├─ ValidationService.validateCoursework(...)
  │     ├─ title not blank, ≤ 80 chars
  │     ├─ module exists in ModuleRepository
  │     ├─ DateUtils.parse -> LocalDate, then range check
  │     ├─ Double.parseDouble -> NumberFormatException becomes ValidationException
  │     └─ negative hours rejected
  │     throws ValidationException  ──▶ shown inline, dialog stays open
  │
  ├─ new Coursework(IdGenerator.nextId(), ..., LocalDateTime.now())
  ├─ CourseworkRepository.add(record)        // ArrayList + bounded Queue
  ├─ UndoManager.push(UndoAction)            // Stack
  ├─ PersistenceService.save(...)            // CsvStore: tmp file + atomic move
  └─ AppListener.dataChanged("Added ...")    // MainFrame.refreshAll()
```

## 4. Persistence format

One line per record, prefixed with its kind, so modules, coursework and tasks share a
single file without fragile section markers:

```
# CampusFlow data v1
MODULE,CS5003NI,Data Structures and Specialist Programming,20
COURSEWORK,3f7a1c2b,Systems report,"Write the report, final draft",CS5003NI,2026-12-16,14.0,HIGH,IN_PROGRESS,2026-12-07 13:40:00
TASK,9a1c55de,3f7a1c2b,Draft the introduction,true
```

- Commas and quotes are handled with RFC 4180 quoting (`CsvUtils`).
- Newlines are escaped as `\n` so one record always occupies one physical line.
- Writes go to `data.csv.tmp` and are moved into place, falling back to a plain replace
  when the file system cannot do an atomic move (for example across a OneDrive reparse
  point).
- A corrupt line raises `IOException` naming the line number.

## 5. Validation rules (brief page 6)

| Rule | Where |
|---|---|
| No duplicate categories | `ValidationService.validateModule` + `ModuleRepository.containsCode` |
| Title not empty | `validateCoursework`, `validateTask` |
| Valid date within a reasonable range | `DateUtils.parse` + `isWithinReasonableRange` (1 year back, 5 years forward) |
| Clear error messages | `ValidationException` messages, shown inline in the dialog |
| No negative numbers | `validateCoursework` hours check, credits range check |
| `NumberFormatException` handled | hours and credits parsing |
| `IOException` handled | `CsvStore.save`, `CsvStore.load`, reported in the status bar / dialog |

## 6. Concurrency and threading

All mutation and Swing work happens on the Event Dispatch Thread (constructed inside
`SwingUtilities.invokeAndWait` / `invokeLater`). File writes are small enough to run
inline; no background threads are used, so there is no shared-state race to manage at
this milestone.

## 7. Known architectural limitations

- Undo history is not persisted across restarts.
- Deleting a module is blocked while coursework references it; there is no "reassign"
  flow yet.
- The dashboard's recently-added queue is rebuilt from the full record list at load time,
  so after a restart it reflects load order, not original creation order.
