# CampusFlow — Evidence Register (Milestone 1)

Every row corresponds to an artefact that exists in this repository. Test IDs refer to
the named checks printed by `tests/com/campusflow/tests/TestRunner.java` and stored in
`TEST_M1_unit_results.txt`. Requirement IDs and PDF pages follow
`docs/requirements/CAMPUSFLOW_MASTER_PLAN.md`.

| Evidence ID | Artefact | Feature | Req + PDF page | Test evidence | Status |
|---|---|---|---|---|---|
| EV-M1-001 | `screenshots/milestone-1/M1_home.png` | Welcome message and workload summary | R9, page 6 | `seed has at least five records` | Captured |
| EV-M1-002 | `screenshots/milestone-1/M1_dashboard.png` | Live totals, submitted, overdue, hours/week, hours/month, completion %, recent queue, due table | R6, page 5 | `total records`, `submitted count`, `overdue count ignores submitted work`, `completion percent` | Captured |
| EV-M1-003 | `screenshots/milestone-1/M1_coursework.png` | Coursework list with status colouring and CRUD toolbar | R3, R4, page 5 | repository add/update/delete checks | Captured |
| EV-M1-004 | `screenshots/milestone-1/M1_modules.png` | Module CRUD, unique codes, coursework counts | R10, page 6 | `duplicate module code rejected`, `module in use is not deleted` | Captured |
| EV-M1-005 | `screenshots/milestone-1/M1_study_tasks.png` | Study-task checklist per coursework | R5, page 5 (LinkedList) | repository tests + UI | Captured |
| EV-M1-006 | `TEST_M1_unit_results.txt` | Validation: empty title, bad date, range, negative hours, non-numeric | R11–R13, page 6 | 11 validation checks | 47/47 pass |
| EV-M1-007 | `TEST_M1_unit_results.txt` | `NumberFormatException` converted to a clear message | R14, page 6 | `non-numeric hours rejected (NumberFormatException path)` | Pass |
| EV-M1-008 | `TEST_M1_unit_results.txt` | `IOException` on corrupt data file, with line number | R14, page 6 | `corrupt line raises IOException`, `IOException names the line number` | Pass |
| EV-M1-009 | `TEST_M1_unit_results.txt` | Bounded FIFO queue, newest-first display | R18, page 7 | `recent queue is bounded at 5`, `recent feed is newest first` | Pass |
| EV-M1-010 | `TEST_M1_unit_results.txt` | Stack undo/redo | R5, page 5 | `undo removes the added record`, `redo restores the record` | Pass |
| EV-M1-011 | `TEST_M1_unit_results.txt` | CSV round trip with commas and quotes | R3, page 5 | `quoted title reloaded exactly`, `hours reloaded` | Pass |
| EV-M1-012 | `architecture/architecture.md` | MVC layers, class diagram, sequence | R3, page 5 | — | Documented |
| EV-M1-013 | `wireframes/M1_wireframes.md` | All six screens wireframed | R23, page 7 | — | Documented |
| EV-M1-014 | `build.xml` + jar build | Mandatory Java, Swing and Ant | R31, page 10 | `BUILD SUCCESSFUL` for `ant jar` | Verified |

## Not yet evidenced (Milestone 2)

- Binary search by title/date and duplicate handling
- Linear search partial matches
- Sort ascending/descending by date and hours
- Two-PC portability run
- 12,000-word report

## Reproducing this evidence

```bash
ant test    # regenerates TEST_M1_unit_results.txt
ant jar     # regenerates dist/CampusFlow.jar
```

The screenshots were captured from the running application by launching it and taking a
screen capture of each screen; they were not edited or mocked up.
