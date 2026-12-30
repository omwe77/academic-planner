package com.academicplanner.tests;

import com.academicplanner.controller.AppContext;
import com.academicplanner.controller.CourseworkController;
import com.academicplanner.controller.ModuleController;
import com.academicplanner.model.Coursework;
import com.academicplanner.model.Module;
import com.academicplanner.model.Priority;
import com.academicplanner.model.Role;
import com.academicplanner.model.Status;
import com.academicplanner.model.StudyTask;
import com.academicplanner.model.User;
import com.academicplanner.controller.StudyTaskController;
import com.academicplanner.repository.CourseworkRepository;
import com.academicplanner.repository.ModuleRepository;
import com.academicplanner.repository.StudyTaskRepository;
import com.academicplanner.service.CsvStore;
import com.academicplanner.service.PersistenceService;
import com.academicplanner.service.SearchSortService;
import com.academicplanner.service.SeedData;
import com.academicplanner.service.ValidationException;
import com.academicplanner.service.ValidationService;
import com.academicplanner.util.CsvUtils;
import com.academicplanner.view.ReportsPanel;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Dependency-free test harness.
 *
 * <p>
 * Run with {@code java -cp "build\classes;build\test-classes" com.academicplanner.tests.TestRunner}.
 * A successful check prints {@code PASS} and the test name; a failing check prints
 * {@code FAIL}, the test name and the actual observed value, and the process exits
 * non-zero. The output file is the test evidence for the report.</p>
 */
public final class TestRunner {

    private static int passed;
    private static int failed;
    private static final StringBuilder failures = new StringBuilder();

    private TestRunner() {
    }

    public static void main(String[] args) {
        System.out.println("Academic Planner test harness");
        System.out.println("Date: " + LocalDateTime.now());
        System.out.println("Java: " + System.getProperty("java.version"));
        System.out.println("------------------------------------------------------------");

        run("validation", TestRunner::validationTests);
        run("coursework repository", TestRunner::courseworkRepositoryTests);
        run("module duplicate rules", TestRunner::moduleTests);
        run("undo and redo", TestRunner::undoTests);
        run("study tasks", TestRunner::studyTaskTests);
        run("task persistence", TestRunner::taskPersistenceTests);
        run("task file validation", TestRunner::taskFileValidationTests);
        run("CSV utilities", TestRunner::csvUtilityTests);
        run("persistence round trip", TestRunner::persistenceTests);
        run("corrupt file handling", TestRunner::corruptFileTests);
        run("first-run seed data", TestRunner::seedTests);
        run("dashboard figures", TestRunner::dashboardTests);
        run("merge sort", TestRunner::mergeSortTests);
        run("binary search", TestRunner::binarySearchTests);
        run("linear search", TestRunner::linearSearchTests);
        run("auth and role separation", TestRunner::authAndRoleTests);
        run("timetable and exams", TestRunner::scheduleAndExamTests);
        run("reports and module guards", TestRunner::reportsAndGuardTests);
        run("csv safety and migration", TestRunner::csvSafetyAndMigrationTests);
        run("progress undo and save errors", TestRunner::progressUndoAndSaveErrorTests);
        run("queue sync, undo safety, and csv cleanup", TestRunner::queueUndoAndCsvCleanupTests);
        run("undo ui sync and admin registration", TestRunner::undoUiSyncAndAdminRegTests);
        run("save failure controller and UI contract", TestRunner::saveFailureUiContractTests);
        run("strict calendar date validation", TestRunner::strictDateValidationTests);
        run("malformed credential hash and salt handling", TestRunner::credentialValidationTests);

        System.out.println("------------------------------------------------------------");
        System.out.println("Passed: " + passed + "   Failed: " + failed);
        if (failed > 0) {
            System.out.println();
            System.out.println("FAILURES:");
            System.out.print(failures);
            System.exit(1);
        }
        System.out.println("RESULT: ALL TESTS PASSED");
    }

    private interface TestGroup {

        void execute() throws Exception;
    }

    private static void run(String name, TestGroup group) {
        System.out.println();
        System.out.println("== " + name + " ==");
        try {
            group.execute();
        } catch (Exception ex) {
            fail("group \"" + name + "\" threw " + ex.getClass().getSimpleName() + ": " + ex.getMessage());
        }
    }

    // ------------------------------------------------------------------ tests
    private static void validationTests() throws Exception {
        ValidationService validation = new ValidationService();
        ModuleRepository modules = new ModuleRepository();
        modules.add(new Module("CS5003NI", "Data Structures", 20));

        expectValidation("empty title rejected",
                () -> validation.validateCoursework("", "d", "CS5003NI", "2026-12-18", "4", modules),
                "Title is required");

        expectValidation("whitespace-only title rejected",
                () -> validation.validateCoursework("   ", "d", "CS5003NI", "2026-12-18", "4", modules),
                "Title is required");

        expectValidation("negative hours rejected",
                () -> validation.validateCoursework("Report", "d", "CS5003NI", "2026-12-18", "-2", modules),
                "cannot be negative");

        expectValidation("non-numeric hours rejected (NumberFormatException path)",
                () -> validation.validateCoursework("Report", "d", "CS5003NI", "2026-12-18", "four", modules),
                "must be a number");

        expectValidation("malformed date rejected",
                () -> validation.validateCoursework("Report", "d", "CS5003NI", "18/12/2026", "4", modules),
                "valid date");

        expectValidation("date far in the past rejected",
                () -> validation.validateCoursework("Report", "d", "CS5003NI", "2001-01-01", "4", modules),
                "between");

        expectValidation("unknown module rejected",
                () -> validation.validateCoursework("Report", "d", "XX9999", "2026-12-18", "4", modules),
                "does not exist");

        ValidationService.CourseworkInput ok = validation.validateCoursework(
                "  Report  ", "  draft the report ", "CS5003NI", "2030-01-10", "2.5", modules);
        check("valid input trims title", "Report".equals(ok.getTitle()), ok.getTitle());
        check("valid input parses date", LocalDate.of(2030, 1, 10).equals(ok.getDueDate()), ok.getDueDate());
        check("valid input parses hours", ok.getEstimatedHours() == 2.5, ok.getEstimatedHours());

        expectValidation("empty task rejected",
                () -> validation.validateTask(""), "required");
    }

    private static void courseworkRepositoryTests() {
        CourseworkRepository repository = new CourseworkRepository();
        for (int i = 1; i <= 7; i++) {
            repository.add(sample("Coursework " + i));
        }

        check("size after adding 7", repository.size() == 7, repository.size());
        check("recent queue is bounded at 5",
                repository.getRecentNewestFirst().size() == 5,
                repository.getRecentNewestFirst().size());
        check("recent feed is newest first",
                "Coursework 7".equals(repository.getRecentNewestFirst().get(0).getTitle()),
                repository.getRecentNewestFirst().get(0).getTitle());

        Coursework first = repository.getAll().get(0);
        first.setTitle("Renamed");
        check("update by id", repository.update(first), true);
        check("updated title is stored",
                "Renamed".equals(repository.findById(first.getId()).getTitle()),
                repository.findById(first.getId()).getTitle());

        Coursework removed = repository.delete(first.getId());
        check("delete returns the removed record", removed != null, removed);
        check("size after delete", repository.size() == 6, repository.size());
        check("finds nothing after delete", repository.findById(first.getId()) == null, null);
    }

    private static void moduleTests() throws Exception {
        AppContext context = new AppContext(new PersistenceService(tempDir().resolve("m.csv")));
        signInTestAdmin(context);
        ModuleRepository modules = context.getModuleRepository();
        CourseworkRepository courseworks = context.getCourseworkRepository();
        ModuleController controller = context.getModuleController();

        controller.add("CS5003NI", "Data Structures", "20");
        check("module added", modules.size() == 1, modules.size());

        expectValidation("duplicate module code rejected",
                () -> controller.add("cs5003ni", "Another name", "20"),
                "already exists");

        controller.add("CS5001NI", "Networks", "20");
        check("second module added", modules.size() == 2, modules.size());

        courseworks.add(new Coursework("cw1", "Report", "d", "CS5003NI",
                LocalDate.now().plusDays(7), 4, com.academicplanner.model.Priority.HIGH,
                Status.NOT_STARTED, LocalDateTime.now()));

        controller.delete("CS5003NI");
        check("module in use is not deleted", modules.size() == 2, modules.size());
    }

    private static void undoTests() throws Exception {
        AppContext context = new AppContext(new PersistenceService(tempDir().resolve("u.csv")));
        signInTestAdmin(context);
        ModuleRepository modules = context.getModuleRepository();
        modules.add(new Module("CS5003NI", "Data Structures", 20));

        CourseworkController controller = context.getCourseworkController();
        Coursework created = controller.add("Report", "d", "CS5003NI", "2030-01-10", "4");
        check("record added", context.getCourseworkRepository().size() == 1, context.getCourseworkRepository().size());
        check("undo available", context.getUndoManager().canUndo(), true);

        controller.undo();
        check("undo removes the added record",
                context.getCourseworkRepository().size() == 0,
                context.getCourseworkRepository().size());
        check("redo available after undo", context.getUndoManager().canRedo(), true);

        controller.redo();
        check("redo restores the record",
                context.getCourseworkRepository().findById(created.getId()) != null,
                context.getCourseworkRepository().size());
    }

    private static void studyTaskTests() throws Exception {
        AppContext context = new AppContext(new PersistenceService(tempDir().resolve("tasks.csv")));
        signInTestAdmin(context);
        context.getModuleRepository().add(new Module("CS5003NI", "Data Structures", 20));

        CourseworkController courseworks = context.getCourseworkController();
        StudyTaskController controller = context.getStudyTaskController();
        StudyTaskRepository repository = context.getStudyTaskRepository();

        Coursework first = courseworks.add("Report", "d", "CS5003NI", "2030-01-10", "4");
        Coursework second = courseworks.add("Exam prep", "d", "CS5003NI", "2030-02-10", "6");

        controller.add(first.getId(), "  Draft the introduction  ");
        StudyTask created = repository.listFor(first.getId()).get(0);
        check("task title is trimmed", "Draft the introduction".equals(created.getTitle()), created.getTitle());
        check("new task starts incomplete", !created.isDone(), created.isDone());
        check("task id is non-empty", created.getId() != null && !created.getId().isEmpty(), created.getId());
        check("task is linked to its coursework",
                first.getId().equals(created.getCourseworkId()), created.getCourseworkId());

        controller.add(first.getId(), "Collect evidence");
        controller.add(second.getId(), "Revise chapter 2");
        Set<String> ids = new HashSet<>();
        for (StudyTask task : repository.getAll()) {
            ids.add(task.getId());
        }
        check("generated task ids are unique", ids.size() == repository.size(), ids);

        expectValidation("whitespace-only task title rejected",
                () -> controller.add(first.getId(), "   "), "required");

        controller.add(first.getId(), "a".repeat(100));
        check("100 character task title accepted",
                repository.listFor(first.getId()).size() == 3, repository.listFor(first.getId()).size());
        expectValidation("101 character task title rejected",
                () -> controller.add(first.getId(), "a".repeat(101)), "100 characters");

        List<StudyTask> forFirst = repository.listFor(first.getId());
        boolean onlyFirst = true;
        for (StudyTask task : forFirst) {
            if (!first.getId().equals(task.getCourseworkId())) {
                onlyFirst = false;
            }
        }
        check("listFor returns only the requested coursework", onlyFirst && forFirst.size() == 3, forFirst.size());
        check("listFor keeps insertion order",
                "Draft the introduction".equals(forFirst.get(0).getTitle())
                && "Collect evidence".equals(forFirst.get(1).getTitle()),
                titles(forFirst));
        check("listFor for another coursework is separate",
                repository.listFor(second.getId()).size() == 1, repository.listFor(second.getId()).size());

        controller.toggle(created.getId());
        check("toggle marks an incomplete task complete",
                repository.findById(created.getId()).isDone(), repository.findById(created.getId()).isDone());
        controller.toggle(created.getId());
        check("toggle marks a complete task incomplete",
                !repository.findById(created.getId()).isDone(), repository.findById(created.getId()).isDone());

        StudyTask collected = forFirst.get(1);
        int beforeDelete = repository.size();
        controller.delete(collected.getId());
        check("deleting one task leaves the others intact",
                repository.size() == beforeDelete - 1 && repository.findById(created.getId()) != null,
                repository.size());

        int beforeDeleteFor = repository.size();
        int cascaded = repository.deleteFor(second.getId());
        check("deleteFor removes only the matching coursework's tasks",
                cascaded == 1 && repository.size() == beforeDeleteFor - 1
                && repository.listFor(first.getId()).size() == 2,
                cascaded + " removed, " + repository.size() + " left");

        int sizeBeforeDuplicate = repository.size();
        String titleBeforeDuplicate = repository.findById(created.getId()).getTitle();
        expectRejected("duplicate task id is rejected",
                () -> repository.add(new StudyTask(created.getId(), first.getId(), "Duplicate", false)),
                "already exists");
        check("duplicate rejection leaves the existing record intact",
                repository.size() == sizeBeforeDuplicate
                && titleBeforeDuplicate.equals(repository.findById(created.getId()).getTitle()),
                repository.size());

        StudyTaskRepository atomicRepository = new StudyTaskRepository();
        atomicRepository.add(new StudyTask("existing-task", first.getId(), "Existing", false));
        List<String> originalIds = ids(atomicRepository.getAll());
        List<StudyTask> duplicateLoaded = new ArrayList<>();
        duplicateLoaded.add(new StudyTask("new-task", first.getId(), "First", false));
        duplicateLoaded.add(new StudyTask("new-task", first.getId(), "Second", false));
        expectRejected("replaceAll rejects duplicate ids in incoming collection",
                () -> atomicRepository.replaceAll(duplicateLoaded), "already exists");
        check("replaceAll duplicate keeps repository size",
                atomicRepository.size() == 1, atomicRepository.size());
        check("replaceAll duplicate keeps original ids",
                originalIds.equals(ids(atomicRepository.getAll())), ids(atomicRepository.getAll()));

        List<StudyTask> collidingLoaded = new ArrayList<>();
        collidingLoaded.add(new StudyTask("existing-task", first.getId(), "Collision", false));
        expectRejected("replaceAll rejects an id already in the repository",
                () -> atomicRepository.replaceAll(collidingLoaded), "already exists");
        check("replaceAll collision keeps repository size",
                atomicRepository.size() == 1, atomicRepository.size());
        check("replaceAll collision keeps original ids",
                originalIds.equals(ids(atomicRepository.getAll())), ids(atomicRepository.getAll()));

        AppContext undoContext = new AppContext(new PersistenceService(tempDir().resolve("task-undo.csv")));
        signInTestAdmin(undoContext);
        undoContext.getModuleRepository().add(new Module("CS5003NI", "Data Structures", 20));
        CourseworkController undoCourseworks = undoContext.getCourseworkController();
        StudyTaskController undoTasks = undoContext.getStudyTaskController();
        StudyTaskRepository undoRepository = undoContext.getStudyTaskRepository();
        Coursework coursework = undoCourseworks.add("Report", "d", "CS5003NI", "2030-01-10", "4");

        undoTasks.add(coursework.getId(), "One");
        undoCourseworks.undo();
        check("undo of task creation removes the task", undoRepository.size() == 0, undoRepository.size());
        undoCourseworks.redo();
        check("redo of task creation restores the task",
                undoRepository.size() == 1
                && "One".equals(undoRepository.listFor(coursework.getId()).get(0).getTitle()),
                titles(undoRepository.getAll()));

        String toggledId = undoRepository.listFor(coursework.getId()).get(0).getId();
        undoTasks.toggle(toggledId);
        undoCourseworks.undo();
        check("undo of a toggle restores the previous state",
                !undoRepository.findById(toggledId).isDone(), undoRepository.findById(toggledId).isDone());
        undoCourseworks.redo();
        check("redo of a toggle reapplies it",
                undoRepository.findById(toggledId).isDone(), undoRepository.findById(toggledId).isDone());

        undoTasks.add(coursework.getId(), "Two");
        undoTasks.add(coursework.getId(), "Three");
        String middleId = undoRepository.listFor(coursework.getId()).get(1).getId();
        undoTasks.delete(middleId);
        undoCourseworks.undo();
        check("undo of task deletion restores the original position",
                "One, Two, Three".equals(titles(undoRepository.getAll())), titles(undoRepository.getAll()));

        AppContext cascade = new AppContext(new PersistenceService(tempDir().resolve("cascade.csv")));
        signInTestAdmin(cascade);
        cascade.getModuleRepository().add(new Module("CS5003NI", "Data Structures", 20));
        CourseworkController cascadeCourseworks = cascade.getCourseworkController();
        StudyTaskController cascadeTasks = cascade.getStudyTaskController();
        StudyTaskRepository cascadeRepository = cascade.getStudyTaskRepository();

        Coursework doomed = cascadeCourseworks.add("Doomed", "d", "CS5003NI", "2030-01-10", "4");
        Coursework kept = cascadeCourseworks.add("Kept", "d", "CS5003NI", "2030-02-10", "6");

        cascadeTasks.add(doomed.getId(), "Task A");
        cascadeTasks.add(kept.getId(), "Task D");
        cascadeTasks.add(doomed.getId(), "Task B");
        cascadeTasks.add(doomed.getId(), "Task C");
        String taskAId = cascadeRepository.listFor(doomed.getId()).get(0).getId();
        String taskBId = cascadeRepository.listFor(doomed.getId()).get(1).getId();
        cascadeTasks.toggle(taskAId);

        String doomedId = doomed.getId();
        cascadeCourseworks.delete(doomedId);
        check("deleting coursework cascades to its tasks",
                cascadeRepository.size() == 1
                && cascadeCourseworks.getRepository().findById(doomedId) == null,
                titles(cascadeRepository.getAll()));

        cascadeCourseworks.undo();
        check("undoing coursework deletion restores the coursework",
                cascadeCourseworks.getRepository().findById(doomedId) != null,
                cascadeCourseworks.getRepository().size());
        check("undoing coursework deletion restores every task",
                cascadeRepository.size() == 4, titles(cascadeRepository.getAll()));
        check("restored tasks keep their completion states",
                cascadeRepository.findById(taskAId) != null && cascadeRepository.findById(taskAId).isDone()
                && cascadeRepository.findById(taskBId) != null
                && !cascadeRepository.findById(taskBId).isDone(),
                titles(cascadeRepository.getAll()));
        check("restored tasks keep their global order",
                "Task A, Task D, Task B, Task C".equals(titles(cascadeRepository.getAll())),
                titles(cascadeRepository.getAll()));

        cascadeCourseworks.redo();
        check("redoing coursework deletion removes the tasks again",
                cascadeRepository.size() == 1
                && cascadeCourseworks.getRepository().findById(doomedId) == null,
                titles(cascadeRepository.getAll()));

        AppContext orphans = new AppContext(new PersistenceService(tempDir().resolve("orphans.csv")));
        signInTestAdmin(orphans);
        orphans.getModuleRepository().add(new Module("CS5003NI", "Data Structures", 20));
        StudyTaskController orphanTasks = orphans.getStudyTaskController();
        expectValidation("task rejected for unknown coursework",
                () -> orphanTasks.add("missing-id", "Orphan task"), "does not exist");
        expectValidation("task rejected for null coursework id",
                () -> orphanTasks.add(null, "Orphan task"), "coursework");
        expectValidation("task rejected for blank coursework id",
                () -> orphanTasks.add("   ", "Orphan task"), "coursework");
        check("no orphan tasks were created",
                orphans.getStudyTaskRepository().size() == 0, orphans.getStudyTaskRepository().size());

        int sizeBeforeCopy = repository.size();
        repository.getAll().clear();
        check("getAll returns a defensive copy", repository.size() == sizeBeforeCopy, repository.size());

        if (repository.size() > 0) {
            StudyTask exposedTask = repository.getAll().get(0);
            String storedTitle = repository.findById(exposedTask.getId()).getTitle();
            exposedTask.setTitle("Mutated through getAll");
            check("getAll returns detached task copies",
                    storedTitle.equals(repository.findById(exposedTask.getId()).getTitle()),
                    repository.findById(exposedTask.getId()).getTitle());
        }
    }

    private static void taskPersistenceTests() throws Exception {
        Path file = tempDir().resolve("task-round-trip.csv");

        AppContext first = new AppContext(new PersistenceService(file));
        signInTestAdmin(first);
        first.getModuleRepository().add(new Module("CS5003NI", "Data Structures", 20));
        Coursework coursework = first.getCourseworkController().add("Report", "d", "CS5003NI", "2030-01-10", "4");
        StudyTaskController controller = first.getStudyTaskController();

        controller.add(coursework.getId(), "Plain task");
        controller.add(coursework.getId(), "Comma, quote \" and newline\nsecond line");
        controller.add(coursework.getId(), "Completed task");
        List<StudyTask> written = first.getStudyTaskRepository().listFor(coursework.getId());
        controller.toggle(written.get(2).getId());

        List<String> expectedIds = ids(first.getStudyTaskRepository().getAll());

        first.getPersistenceService().save(first.getModuleRepository(),
                first.getCourseworkRepository(), first.getStudyTaskRepository());

        AppContext second = new AppContext(new PersistenceService(file));
        second.getPersistenceService().loadInto(second.getModuleRepository(),
                second.getCourseworkRepository(), second.getStudyTaskRepository());
        List<StudyTask> loaded = second.getStudyTaskRepository().getAll();

        check("study tasks survive saving and loading", loaded.size() == 3, loaded.size());
        check("task ids and order are preserved", expectedIds.equals(ids(loaded)), ids(loaded));
        check("task titles keep commas, quotes and newlines",
                "Comma, quote \" and newline\nsecond line".equals(loaded.get(1).getTitle()),
                loaded.get(1).getTitle());
        check("task completion states are preserved",
                !loaded.get(0).isDone() && !loaded.get(1).isDone() && loaded.get(2).isDone(),
                loaded.get(0).isDone() + ", " + loaded.get(1).isDone() + ", " + loaded.get(2).isDone());
        check("task coursework association is preserved",
                coursework.getId().equals(loaded.get(2).getCourseworkId()),
                loaded.get(2).getCourseworkId());
    }

    private static void taskFileValidationTests() throws Exception {
        expectCorruptTaskLine("invalid completion value rejected",
                "TASK,abc12345,cw1,Title,yes\n", "line 2", "completion");
        expectCorruptTaskLine("numeric completion value rejected",
                "TASK,abc12345,cw1,Title,1\n", "line 2", "completion");
        expectCorruptTaskLine("duplicate task id in file rejected",
                "TASK,abc12345,cw1,One,false\nTASK,abc12345,cw1,Two,false\n", "line 3", "duplicate");

        Path file = tempDir().resolve("task-ok.csv");
        Files.write(file, ("# Academic Planner data v1\n"
                + "TASK,abc12345,cw1,Upper case value,TRUE\n").getBytes(StandardCharsets.UTF_8));
        CsvStore.Snapshot snapshot = new CsvStore(file).load();
        check("upper case TRUE loads as complete",
                snapshot.getTasks().size() == 1 && snapshot.getTasks().get(0).isDone(),
                snapshot.getTasks().size());
    }

    private static void expectCorruptTaskLine(String name, String body,
            String expectedLine, String expectedText) {
        try {
            Path file = tempDir().resolve("task-bad.csv");
            Files.write(file, ("# Academic Planner data v1\n" + body).getBytes(StandardCharsets.UTF_8));
            new CsvStore(file).load();
            fail(name + " (no exception thrown)");
        } catch (IOException ex) {
            String message = ex.getMessage() == null ? "" : ex.getMessage();
            check(name, message.contains(expectedLine)
                    && message.toLowerCase().contains(expectedText), message);
        } catch (Exception ex) {
            fail(name + " (unexpected " + ex.getClass().getSimpleName() + ": " + ex.getMessage() + ")");
        }
    }

    private static void csvUtilityTests() {
        check("plain field unchanged", "Report".equals(CsvUtils.escape("Report")), CsvUtils.escape("Report"));
        String tricky = "Report, final \"draft\"";
        List<String> fields = CsvUtils.split(CsvUtils.join(tricky, "20"));
        check("comma and quote survive round trip", tricky.equals(fields.get(0)), fields.get(0));
        check("second field survives round trip", "20".equals(fields.get(1)), fields.get(1));
    }

    private static void persistenceTests() throws Exception {
        Path dir = tempDir();
        Path file = dir.resolve("data.csv");

        AppContext first = new AppContext(new PersistenceService(file));
        first.getModuleRepository().add(new Module("CS5003NI", "Data Structures", 20));
        Coursework coursework = new Coursework("id1", "Report, part 1", "Line one\nLine two",
                "CS5003NI", LocalDate.of(2030, 1, 10), 12.5,
                com.academicplanner.model.Priority.HIGH, Status.IN_PROGRESS, LocalDateTime.now());
        first.getCourseworkRepository().add(coursework);
        first.getPersistenceService().save(first.getModuleRepository(),
                first.getCourseworkRepository(), first.getStudyTaskRepository());

        check("data file created", Files.exists(file), file);

        AppContext second = new AppContext(new PersistenceService(file));
        second.getPersistenceService().loadInto(second.getModuleRepository(),
                second.getCourseworkRepository(), second.getStudyTaskRepository());

        check("module reloaded", second.getModuleRepository().size() == 1, second.getModuleRepository().size());
        check("coursework reloaded", second.getCourseworkRepository().size() == 1,
                second.getCourseworkRepository().size());
        Coursework loaded = second.getCourseworkRepository().findById("id1");
        check("quoted title reloaded exactly",
                "Report, part 1".equals(loaded.getTitle()),
                loaded.getTitle());
        check("multiline description survives persistence round trip",
                "Line one\nLine two".equals(loaded.getDescription()),
                loaded.getDescription());
        check("hours reloaded", loaded.getEstimatedHours() == 12.5, loaded.getEstimatedHours());
        check("status reloaded", loaded.getStatus() == Status.IN_PROGRESS, loaded.getStatus());
        check("due date reloaded",
                LocalDate.of(2030, 1, 10).equals(loaded.getDueDate()), loaded.getDueDate());
    }

    private static void corruptFileTests() throws Exception {
        Path file = tempDir().resolve("bad.csv");
        Files.write(file, ("# Academic Planner data v1\n"
                + "COURSEWORK,id1,Title,d,CS5003NI,not-a-date,4,HIGH,NOT_STARTED,\n")
                .getBytes(StandardCharsets.UTF_8));

        CsvStore store = new CsvStore(file);
        boolean threw = false;
        String message = "";
        try {
            store.load();
        } catch (IOException ex) {
            threw = true;
            message = ex.getMessage();
        }
        check("corrupt line raises IOException", threw, threw);
        check("IOException names the line number", message.contains("line 2"), message);
    }

    private static void seedTests() {
        List<Coursework> seeded = SeedData.coursework();
        check("seed has at least five records", seeded.size() >= 5, seeded.size());
        boolean allHaveDates = true;
        for (Coursework coursework : seeded) {
            if (coursework.getDueDate() == null) {
                allHaveDates = false;
            }
        }
        check("every seed record has a due date", allHaveDates, allHaveDates);
    }

    private static void dashboardTests() {
        AppContext context = new AppContext(new PersistenceService(tempDir().resolve("d.csv")));
        CourseworkRepository repository = context.getCourseworkRepository();
        repository.add(new Coursework("a", "Overdue one", "", "CS5003NI",
                LocalDate.now().minusDays(3), 5, com.academicplanner.model.Priority.HIGH,
                Status.NOT_STARTED, LocalDateTime.now()));
        repository.add(new Coursework("b", "Done one", "", "CS5003NI",
                LocalDate.now().plusDays(2), 3, com.academicplanner.model.Priority.LOW,
                Status.SUBMITTED, LocalDateTime.now()));

        check("total records", context.getDashboardController().totalRecords() == 2,
                context.getDashboardController().totalRecords());
        check("submitted count", context.getDashboardController().submittedCount() == 1,
                context.getDashboardController().submittedCount());
        check("overdue count ignores submitted work",
                context.getDashboardController().overdueCount() == 1,
                context.getDashboardController().overdueCount());
        check("upcoming excludes submitted work",
                context.getDashboardController().upcoming(14).size() == 0,
                context.getDashboardController().upcoming(14).size());
        check("completion percent", context.getDashboardController().completionPercent() == 50,
                context.getDashboardController().completionPercent());
    }

    // -------------------------------------------------------------- M2 & Role tests
    private static void mergeSortTests() {
        check("merge sort handles empty list",
                SearchSortService.sortCoursework(new ArrayList<>(),
                        SearchSortService.SortField.DUE_DATE, true).isEmpty(),
                "non-empty");

        List<Coursework> single = List.of(sample("Only"));
        check("merge sort handles single item",
                SearchSortService.sortCoursework(single,
                        SearchSortService.SortField.TITLE, true).size() == 1,
                single.size());

        List<Coursework> items = List.of(
                new Coursework("1", "Zebra", "", "CS5003NI", LocalDate.of(2026, 12, 20), 10.0,
                        Priority.MEDIUM, Status.NOT_STARTED, LocalDateTime.now()),
                new Coursework("2", "Alpha", "", "CS5003NI", LocalDate.of(2026, 12, 10), 4.0,
                        Priority.HIGH, Status.NOT_STARTED, LocalDateTime.now()),
                new Coursework("3", "Beta", "", "CS5003NI", LocalDate.of(2026, 12, 15), 4.0,
                        Priority.LOW, Status.NOT_STARTED, LocalDateTime.now()));

        List<Coursework> byDateAsc = SearchSortService.sortCoursework(items, SearchSortService.SortField.DUE_DATE, true);
        check("merge sort due date ascending",
                "2".equals(byDateAsc.get(0).getId()) && "1".equals(byDateAsc.get(2).getId()),
                byDateAsc.get(0).getId());

        List<Coursework> byHoursDesc = SearchSortService.sortCoursework(items, SearchSortService.SortField.ESTIMATED_HOURS, false);
        check("merge sort hours descending",
                "1".equals(byHoursDesc.get(0).getId()) && byHoursDesc.get(0).getEstimatedHours() == 10.0,
                byHoursDesc.get(0).getEstimatedHours());

        List<Coursework> byHoursAsc = SearchSortService.sortCoursework(items, SearchSortService.SortField.ESTIMATED_HOURS, true);
        check("merge sort preserves relative order on equal keys (stable)",
                "2".equals(byHoursAsc.get(0).getId()) && "3".equals(byHoursAsc.get(1).getId()),
                byHoursAsc.get(0).getId() + "," + byHoursAsc.get(1).getId());
    }

    private static void binarySearchTests() {
        List<Coursework> unsorted = List.of(sample("Zebra"), sample("Alpha"));
        check("isSorted helper detects unsorted input",
                !SearchSortService.isSorted(unsorted, SearchSortService.BY_TITLE_ASC),
                "expected false");
        check("isSorted helper accepts merge-sorted input",
                SearchSortService.isSorted(
                        SearchSortService.mergeSort(unsorted, SearchSortService.BY_TITLE_ASC),
                        SearchSortService.BY_TITLE_ASC),
                "expected true");

        LocalDate d1 = LocalDate.of(2026, 12, 12);
        LocalDate d2 = LocalDate.of(2026, 12, 18);
        List<Coursework> items = List.of(
                new Coursework("1", "Report", "", "CS5003NI", d1, 5, Priority.MEDIUM, Status.NOT_STARTED, LocalDateTime.now()),
                new Coursework("2", "Lab", "", "CS5003NI", d2, 3, Priority.MEDIUM, Status.NOT_STARTED, LocalDateTime.now()),
                new Coursework("3", "Report", "", "CS5002NI", d2, 4, Priority.HIGH, Status.NOT_STARTED, LocalDateTime.now()));

        List<Coursework> titleMatches = SearchSortService.sortAndBinarySearchByTitle(items, "report");
        check("binary search by title returns all duplicates",
                titleMatches.size() == 2, titleMatches.size());

        List<Coursework> dateMatches = SearchSortService.sortAndBinarySearchByDate(items, d2);
        check("binary search by date returns all duplicates",
                dateMatches.size() == 2, dateMatches.size());

        check("binary search returns empty when no match",
                SearchSortService.sortAndBinarySearchByTitle(items, "Missing").isEmpty(),
                "non-empty");
    }

    private static void linearSearchTests() {
        List<Coursework> items = List.of(
                new Coursework("1", "Database Normalisation", "Third normal form", "CS5002NI",
                        LocalDate.of(2026, 12, 18), 5, Priority.MEDIUM, Status.NOT_STARTED, LocalDateTime.now()),
                new Coursework("2", "Network Lab", "Subnetting plan", "CS5001NI",
                        LocalDate.of(2026, 12, 22), 4, Priority.LOW, Status.NOT_STARTED, LocalDateTime.now()));

        check("linear search partial title case-insensitive",
                SearchSortService.linearSearchCoursework(items, "normal").size() == 1,
                SearchSortService.linearSearchCoursework(items, "normal").size());
        check("linear search matches description",
                SearchSortService.linearSearchCoursework(items, "subnetting").size() == 1,
                SearchSortService.linearSearchCoursework(items, "subnetting").size());
        check("linear search matches date fragment",
                SearchSortService.linearSearchCoursework(items, "2026-12-22").size() == 1,
                SearchSortService.linearSearchCoursework(items, "2026-12-22").size());
    }

    private static void authAndRoleTests() throws Exception {
        Path file = tempDir().resolve("auth.csv");
        AppContext ctx = new AppContext(new PersistenceService(file));

        User admin = ctx.getAuthService().setupInitialAdmin(
                "admin1", "Dr. Admin", "secret123".toCharArray(), "secret123".toCharArray());
        check("initial admin created with ADMIN role", admin.getRole() == Role.ADMIN, admin.getRole());
        check("password is salted PBKDF2 hash not plaintext",
                !"secret123".equals(admin.getPasswordHash()) && admin.getSalt() != null,
                admin.getPasswordHash());

        expectValidation("second public admin setup rejected",
                () -> ctx.getAuthService().setupInitialAdmin(
                        "admin2", "Rogue", "secret123".toCharArray(), "secret123".toCharArray()),
                "already configured");

        expectValidation("admin login rejects wrong password",
                () -> ctx.getAuthService().login("admin1", "wrongpass".toCharArray(), Role.ADMIN),
                "invalid credentials");

        expectValidation("mismatched student registration passwords rejected",
                () -> ctx.getAuthService().registerStudent(
                        "stu_mismatch", "Mismatch", "pass123".toCharArray(), "pass999".toCharArray()),
                "do not match");

        User s1 = ctx.getAuthService().registerStudent(
                "stu1", "Alice", "pass123".toCharArray(), "pass123".toCharArray());
        User s2 = ctx.getAuthService().registerStudent(
                "stu2", "Bob", "pass123".toCharArray(), "pass123".toCharArray());
        check("student registration forces STUDENT role", s1.getRole() == Role.STUDENT, s1.getRole());

        expectValidation("student cannot log into admin portal",
                () -> ctx.getAuthService().login("stu1", "pass123".toCharArray(), Role.ADMIN),
                "invalid credentials");

        ctx.getAuthService().login("admin1", "secret123".toCharArray(), Role.ADMIN);
        ctx.getModuleController().add("CS5003NI", "DSA", "20");
        Coursework cw = ctx.getCourseworkController().add("CW1", "Desc", "CS5003NI",
                LocalDate.now().plusDays(7).toString(), "5");

        ctx.getAuthService().login("stu1", "pass123".toCharArray(), Role.STUDENT);
        boolean blocked = false;
        try {
            ctx.getCourseworkController().add("Hack", "Desc", "CS5003NI",
                    LocalDate.now().plusDays(7).toString(), "5");
        } catch (SecurityException ex) {
            blocked = true;
        }
        check("student blocked from admin coursework add", blocked, blocked);

        ctx.getCourseworkController().advanceStatus(cw.getId());
        check("student 1 progress updated personally",
                ctx.getCourseworkController().effectiveStatus(cw) == Status.IN_PROGRESS,
                ctx.getCourseworkController().effectiveStatus(cw));
        ctx.getStudyTaskController().add(cw.getId(), "Alice task");

        ctx.getAuthService().login("stu2", "pass123".toCharArray(), Role.STUDENT);
        check("student 2 progress remains isolated",
                ctx.getCourseworkController().effectiveStatus(cw) == Status.NOT_STARTED,
                ctx.getCourseworkController().effectiveStatus(cw));
        check("student 2 cannot see student 1 study tasks",
                ctx.getStudyTaskController().listFor(cw.getId()).isEmpty(),
                ctx.getStudyTaskController().listFor(cw.getId()).size());
    }

    private static void scheduleAndExamTests() throws Exception {
        Path file = tempDir().resolve("sched.csv");
        AppContext first = new AppContext(new PersistenceService(file));
        signInTestAdmin(first);
        first.getModuleController().add("CS5003NI", "DSA", "20");

        expectValidation("timetable end time not after start time rejected",
                () -> first.getTeachingScheduleController().add("CS5003NI", "L5C1", DayOfWeek.TUESDAY,
                        "11:00", "09:00", "LT-1", "Mr. Dahal"),
                "end time must be after start time");

        first.getTeachingScheduleController().add("CS5003NI", "L5C1", DayOfWeek.MONDAY,
                "09:00", "11:00", "LT-1", "Mr. Dahal");
        expectValidation("timetable conflict detected",
                () -> first.getTeachingScheduleController().add("CS5003NI", "L5C1", DayOfWeek.MONDAY,
                        "10:00", "12:00", "LT-2", "Mr. Dahal"),
                "conflict");

        String examDate = LocalDate.now().plusDays(14).toString();
        first.getExamScheduleController().add("CS5003NI", "L5C1", examDate,
                "09:30", "11:30", "Main Hall", "Bring ID");
        expectValidation("exam conflict detected",
                () -> first.getExamScheduleController().add("CS5003NI", "L5C1", examDate,
                        "10:00", "12:00", "Hall B", "Bring ID"),
                "conflict");

        AppContext second = new AppContext(new PersistenceService(file));
        second.loadAll();
        check("schedules survive CSV round trip",
                second.getTeachingScheduleRepository().size() == 1,
                second.getTeachingScheduleRepository().size());
        check("exams survive CSV round trip",
                second.getExamScheduleRepository().size() == 1,
                second.getExamScheduleRepository().size());
    }

    private static void reportsAndGuardTests() throws Exception {
        Path dir = tempDir();
        AppContext ctx = new AppContext(new PersistenceService(dir.resolve("rep.csv")));
        signInTestAdmin(ctx);
        ctx.getModuleController().add("CS5003NI", "DSA", "20");
        ctx.getModuleController().add("CS5001NI", "Networks", "20");

        Coursework highCw = ctx.getCourseworkController().add("Final Report", "Write report",
                "CS5003NI", LocalDate.now().plusDays(5).toString(), "12",
                Priority.HIGH, Status.IN_PROGRESS);
        check("explicit priority preserved on add", highCw.getPriority() == Priority.HIGH, highCw.getPriority());
        check("explicit status preserved on add", highCw.getStatus() == Status.IN_PROGRESS, highCw.getStatus());

        ctx.getTeachingScheduleController().add("CS5001NI", "L5C1", DayOfWeek.TUESDAY,
                "09:00", "11:00", "Lab-1", "Mr. Thapa");
        ctx.getModuleController().delete("CS5001NI");
        check("module in use by schedule cannot be deleted",
                ctx.getModuleRepository().findByCode("CS5001NI") != null,
                ctx.getModuleRepository().findByCode("CS5001NI"));

        ctx.getExamScheduleController().add("CS5003NI", "L5C1", LocalDate.now().plusDays(10).toString(),
                "09:30", "11:30", "Hall A", "Closed book");
        check("dashboard upcoming exams counts scheduled exam",
                ctx.getDashboardController().upcomingExams(14).size() == 1,
                ctx.getDashboardController().upcomingExams(14).size());

        Path csvOut = dir.resolve("summary.csv");
        new ReportsPanel(ctx).writeReportCsv(csvOut);
        String exported = new String(Files.readAllBytes(csvOut), StandardCharsets.UTF_8);
        check("CSV report export includes header and record",
                exported.contains("Title,Module,DueDate") && exported.contains("Final Report"),
                exported);

        // Module code rename cascades across coursework, schedules, and exams
        ctx.getModuleController().update("CS5003NI", "CS5003X", "DSA Updated", "20");
        check("module rename cascades to coursework",
                "CS5003X".equals(highCw.getModuleCode()), highCw.getModuleCode());
        check("module rename cascades to exams",
                "CS5003X".equals(ctx.getExamScheduleRepository().getAll().get(0).getModuleCode()),
                ctx.getExamScheduleRepository().getAll().get(0).getModuleCode());

        // Study task edit and undo
        ctx.getStudyTaskController().add(highCw.getId(), "Initial step");
        String taskId = ctx.getStudyTaskController().listFor(highCw.getId()).get(0).getId();
        ctx.getStudyTaskController().update(taskId, "Refined step");
        check("study task update saves trimmed title",
                "Refined step".equals(ctx.getStudyTaskRepository().findById(taskId).getTitle()),
                ctx.getStudyTaskRepository().findById(taskId).getTitle());
        ctx.getCourseworkController().undo();
        check("study task edit undo restores previous title",
                "Initial step".equals(ctx.getStudyTaskRepository().findById(taskId).getTitle()),
                ctx.getStudyTaskRepository().findById(taskId).getTitle());

        // Unauthenticated mutation rejected
        ctx.getSessionContext().logout();
        boolean unauthBlocked = false;
        try {
            ctx.getStudyTaskController().add(highCw.getId(), "No auth");
        } catch (SecurityException ex) {
            unauthBlocked = true;
        }
        check("unauthenticated study task add rejected", unauthBlocked, unauthBlocked);
    }

    private static void csvSafetyAndMigrationTests() throws Exception {
        // 1. Truncated & invalid field values with exact line number
        expectCorruptLine("truncated module record rejected",
                "# Academic Planner data v2\nMODULE,CS5001NI,Networks\n", "line 2");
        expectCorruptLine("negative module credits rejected",
                "# Academic Planner data v2\nMODULE,CS5001NI,Networks,-5\n", "line 2");
        expectCorruptLine("truncated coursework record rejected",
                "# Academic Planner data v2\nCOURSEWORK,id1,Title\n", "line 2");
        expectCorruptLine("invalid coursework priority rejected",
                "# Academic Planner data v2\nCOURSEWORK,id1,Title,Desc,CS5001NI,2026-12-20,5.0,URGENT,NOT_STARTED,2026-12-01 10:00:00\n",
                "line 2");
        expectCorruptLine("invalid coursework status rejected",
                "# Academic Planner data v2\nCOURSEWORK,id1,Title,Desc,CS5001NI,2026-12-20,5.0,HIGH,DONE,2026-12-01 10:00:00\n",
                "line 2");
        expectCorruptLine("invalid user active boolean rejected",
                "# Academic Planner data v2\nUSER,u1,alice,Alice,hash,salt,STUDENT,yes\n", "line 2");
        expectCorruptLine("truncated schedule record rejected",
                "# Academic Planner data v2\nSCHEDULE,s1,CS5001NI,L5C1,MONDAY\n", "line 2");
        expectCorruptLine("truncated exam record rejected",
                "# Academic Planner data v2\nEXAM,e1,CS5001NI,L5C1,2027-01-10\n", "line 2");
        expectCorruptLine("invalid progress status rejected",
                "# Academic Planner data v2\nPROGRESS,cw1,u1,FINISHED,2026-12-01 10:00:00\n", "line 2");
        expectCorruptLine("unknown record kind rejected",
                "# Academic Planner data v2\nBOGUS,1,2,3\n", "line 2");

        // 2. Legacy 5-column TASK record compatibility
        Path legacyTaskFile = tempDir().resolve("legacy-task.csv");
        Files.write(legacyTaskFile,
                ("# Academic Planner data v1\nTASK,t1,cw1,Legacy step,true\n").getBytes(StandardCharsets.UTF_8));
        CsvStore.Snapshot snap = new CsvStore(legacyTaskFile).load();
        check("legacy 5-column TASK record still loads",
                snap.getTasks().size() == 1 && snap.getTasks().get(0).isDone(),
                snap.getTasks().size());

        // 3. Corrupt file preserved and saves blocked after failed load
        Path corruptFile = tempDir().resolve("corrupt-preserve.csv");
        String corruptBody = "# Academic Planner data v2\nMODULE,BAD,Broken\n";
        Files.write(corruptFile, corruptBody.getBytes(StandardCharsets.UTF_8));
        AppContext corruptCtx = new AppContext(new PersistenceService(corruptFile));
        boolean loadThrew = false;
        try {
            corruptCtx.loadAll();
        } catch (IOException ex) {
            loadThrew = true;
        }
        check("corrupt data load throws IOException", loadThrew, loadThrew);
        boolean saveBlocked = false;
        try {
            corruptCtx.saveAll();
        } catch (IllegalStateException ex) {
            saveBlocked = ex.getCause() instanceof IOException;
        }
        check("save blocked after failed load", saveBlocked, saveBlocked);
        String afterAttempt = new String(Files.readAllBytes(corruptFile), StandardCharsets.UTF_8);
        check("corrupt original file remains unchanged", corruptBody.equals(afterAttempt), afterAttempt);
        Path backup = PersistenceService.backupCorruptFile(corruptFile);
        check("corrupt backup copy created with identical content",
                backup != null && Files.exists(backup)
                && corruptBody.equals(new String(Files.readAllBytes(backup), StandardCharsets.UTF_8)),
                String.valueOf(backup));

        // 4. Legacy directory migration (all 5 cases)
        Path migBase = tempDir();
        Path noneOld = migBase.resolve("none-old.csv");
        Path noneNew = migBase.resolve("none-new.csv");
        check("migration case: neither path exists",
                PersistenceService.migrateLegacyIfNeeded(noneOld, noneNew).status
                == PersistenceService.MigrationStatus.NONE,
                "status");

        Path onlyNew = migBase.resolve("only-new.csv");
        Files.write(onlyNew, "# Academic Planner data v2\nMODULE,M1,New,10\n".getBytes(StandardCharsets.UTF_8));
        check("migration case: new path only",
                PersistenceService.migrateLegacyIfNeeded(noneOld, onlyNew).status
                == PersistenceService.MigrationStatus.NONE,
                "status");

        Path onlyOld = migBase.resolve("only-old.csv");
        Path migratedTarget = migBase.resolve("migrated-new.csv");
        Files.write(onlyOld, "# Academic Planner data v2\nMODULE,M1,Old,20\n".getBytes(StandardCharsets.UTF_8));
        PersistenceService.MigrationResult migOk = PersistenceService.migrateLegacyIfNeeded(onlyOld, migratedTarget);
        check("migration case: old path only migrates and preserves old",
                migOk.status == PersistenceService.MigrationStatus.MIGRATED
                && Files.exists(onlyOld) && Files.exists(migratedTarget),
                migOk.status);

        Path bothOld = migBase.resolve("both-old.csv");
        Path bothNew = migBase.resolve("both-new.csv");
        Files.write(bothOld, "# Academic Planner data v2\nMODULE,OLD,Old,10\n".getBytes(StandardCharsets.UTF_8));
        Files.write(bothNew, "# Academic Planner data v2\nMODULE,NEW,New,20\n".getBytes(StandardCharsets.UTF_8));
        check("migration case: both paths exist reports conflict without overwrite",
                PersistenceService.migrateLegacyIfNeeded(bothOld, bothNew).status
                == PersistenceService.MigrationStatus.CONFLICT_BOTH_EXIST
                && new String(Files.readAllBytes(bothOld), StandardCharsets.UTF_8).contains("OLD")
                && new String(Files.readAllBytes(bothNew), StandardCharsets.UTF_8).contains("NEW"),
                "conflict");

        Path badOld = migBase.resolve("bad-old.csv");
        Path badTarget = migBase.resolve("bad-target.csv");
        Files.write(badOld, "# Academic Planner data v2\nMODULE,BAD\n".getBytes(StandardCharsets.UTF_8));
        PersistenceService.MigrationResult badRes = PersistenceService.migrateLegacyIfNeeded(badOld, badTarget);
        check("migration case: corrupt old path preserved and target not created",
                badRes.status == PersistenceService.MigrationStatus.LEGACY_CORRUPT
                && Files.exists(badOld) && !Files.exists(badTarget),
                badRes.status);
    }

    private static void expectCorruptLine(String name, String content, String expectedLine) throws IOException {
        Path f = tempDir().resolve("corrupt-case.csv");
        Files.write(f, content.getBytes(StandardCharsets.UTF_8));
        boolean matched = false;
        String observed = "no exception";
        try {
            new CsvStore(f).load();
        } catch (IOException ex) {
            observed = ex.getMessage();
            matched = observed != null && observed.contains(expectedLine);
        }
        check(name, matched, observed);
    }

    private static void progressUndoAndSaveErrorTests() throws Exception {
        Path file = tempDir().resolve("progress-undo.csv");
        AppContext ctx = new AppContext(new PersistenceService(file));
        User admin = ctx.getAuthService().setupInitialAdmin(
                "admin-u", "Admin", "secret123".toCharArray(), "secret123".toCharArray());
        User stu1 = ctx.getAuthService().registerStudent(
                "stu-a", "Alice", "secret123".toCharArray(), "secret123".toCharArray());
        User stu2 = ctx.getAuthService().registerStudent(
                "stu-b", "Bob", "secret123".toCharArray(), "secret123".toCharArray());

        ctx.getSessionContext().setCurrentUser(admin);
        ctx.getModuleController().add("CS5003NI", "DSA", "20");
        Coursework cw = ctx.getCourseworkController().add("CW Progress", "Desc", "CS5003NI",
                LocalDate.now().plusDays(10).toString(), "6", Priority.HIGH, Status.NOT_STARTED);

        // Two students set different progress statuses
        ctx.getSessionContext().setCurrentUser(stu1);
        ctx.getCourseworkController().advanceStatus(cw.getId()); // IN_PROGRESS
        ctx.getCourseworkController().advanceStatus(cw.getId()); // SUBMITTED
        ctx.getStudyTaskController().add(cw.getId(), "Alice task");

        ctx.getSessionContext().setCurrentUser(stu2);
        ctx.getCourseworkController().advanceStatus(cw.getId()); // IN_PROGRESS

        // Admin deletes coursework -> cascades to tasks and both students' progress
        ctx.getSessionContext().setCurrentUser(admin);
        ctx.getCourseworkController().delete(cw.getId());
        check("delete clears progress records",
                ctx.getCourseworkRepository().findById(cw.getId()) == null
                && ctx.getStudyTaskRepository().listFor(cw.getId()).isEmpty(),
                "deleted");

        // Undo restores coursework, task, and BOTH students' exact progress
        ctx.getCourseworkController().undo();
        ctx.getSessionContext().setCurrentUser(stu1);
        Status stu1After = ctx.getCourseworkController().effectiveStatus(cw);
        ctx.getSessionContext().setCurrentUser(stu2);
        Status stu2After = ctx.getCourseworkController().effectiveStatus(cw);
        check("undo restores both students exact progress",
                stu1After == Status.SUBMITTED && stu2After == Status.IN_PROGRESS
                && ctx.getStudyTaskRepository().listFor(cw.getId()).size() == 1,
                stu1After + " / " + stu2After);

        // Redo deletes coursework, task, and progress again
        ctx.getSessionContext().setCurrentUser(admin);
        ctx.getCourseworkController().redo();
        ctx.getSessionContext().setCurrentUser(stu1);
        Status stu1Redo = ctx.getCourseworkController().effectiveStatus(cw);
        check("redo removes restored progress again",
                ctx.getCourseworkRepository().findById(cw.getId()) == null && stu1Redo == Status.NOT_STARTED,
                stu1Redo);

        // Save failure rollback & UI sync across controllers
        java.util.concurrent.atomic.AtomicInteger errorCount = new java.util.concurrent.atomic.AtomicInteger();
        final String[] lastDataMsg = {""};
        com.academicplanner.controller.AppListener spy = new com.academicplanner.controller.AppListener() {
            @Override
            public void dataChanged(String message) {
                lastDataMsg[0] = message;
            }

            @Override
            public void error(String message) {
                errorCount.incrementAndGet();
            }
        };
        com.academicplanner.repository.ModuleRepository modRepo = new com.academicplanner.repository.ModuleRepository();
        modRepo.add(new Module("CS5001NI", "Net", 20));
        com.academicplanner.repository.TeachingScheduleRepository schRepo
                = new com.academicplanner.repository.TeachingScheduleRepository();
        com.academicplanner.controller.SessionContext sess = new com.academicplanner.controller.SessionContext();
        sess.setCurrentUser(admin);
        com.academicplanner.controller.TeachingScheduleController failingSch
                = new com.academicplanner.controller.TeachingScheduleController(
                        schRepo, modRepo, sess, () -> {
                            throw new IllegalStateException(new IOException("disk full"));
                        });
        failingSch.setListener(spy);
        failingSch.add("CS5001NI", "L5C1", DayOfWeek.MONDAY, "09:00", "11:00", "R1", "Staff");
        check("teaching schedule save failure rolls back and reports error",
                errorCount.get() == 1 && schRepo.getAll().isEmpty() && lastDataMsg[0].startsWith("Save failed"),
                "errors=" + errorCount.get() + ",size=" + schRepo.getAll().size() + ",msg=" + lastDataMsg[0]);

        // Toggle save flag to test add/update/delete rollback across Coursework, Module, StudyTask, and Exam
        final boolean[] failSave = {false};
        Runnable conditionalSave = () -> {
            if (failSave[0]) {
                throw new IllegalStateException(new IOException("simulated disk error"));
            }
        };
        com.academicplanner.repository.ModuleRepository rMod = new com.academicplanner.repository.ModuleRepository();
        CourseworkRepository rCw = new CourseworkRepository();
        StudyTaskRepository rTask = new StudyTaskRepository();
        com.academicplanner.repository.TeachingScheduleRepository rSch
                = new com.academicplanner.repository.TeachingScheduleRepository();
        com.academicplanner.repository.ExamScheduleRepository rEx
                = new com.academicplanner.repository.ExamScheduleRepository();
        com.academicplanner.repository.CourseworkProgressRepository rProg
                = new com.academicplanner.repository.CourseworkProgressRepository();
        com.academicplanner.repository.UndoManager rUndo = new com.academicplanner.repository.UndoManager();
        ValidationService rVal = new ValidationService();
        com.academicplanner.repository.UserRepository rUsers = new com.academicplanner.repository.UserRepository();
        com.academicplanner.controller.SessionContext rSess = new com.academicplanner.controller.SessionContext();
        com.academicplanner.service.AuthService rAuth = new com.academicplanner.service.AuthService(rUsers, rSess);
        PersistenceService rPers = new PersistenceService(tempDir().resolve("unused.csv"));

        // AuthService failed save rollback for initial admin setup & student registration
        failSave[0] = true;
        boolean adminSaveBlocked = false;
        try {
            rAuth.setupInitialAdmin("adm1", "Admin", "secret123".toCharArray(), "secret123".toCharArray(), conditionalSave);
        } catch (ValidationException ex) {
            adminSaveBlocked = true;
        }
        check("failed admin setup save rolls back user and keeps session unauthenticated",
                adminSaveBlocked && !rUsers.hasAdmin() && !rSess.isAuthenticated(),
                rUsers.size() + " / " + rSess.isAuthenticated());

        failSave[0] = false;
        User rAdmin = rAuth.setupInitialAdmin("adm1", "Admin", "secret123".toCharArray(), "secret123".toCharArray(), conditionalSave);
        failSave[0] = true;
        rSess.logout();
        boolean stuSaveBlocked = false;
        try {
            rAuth.registerStudent("stu-x", "Student X", "secret123".toCharArray(), "secret123".toCharArray(), conditionalSave);
        } catch (ValidationException ex) {
            stuSaveBlocked = true;
        }
        check("failed student reg save rolls back user and keeps session unauthenticated",
                stuSaveBlocked && rUsers.findByUsername("stu-x") == null && !rSess.isAuthenticated(),
                String.valueOf(rUsers.findByUsername("stu-x")));

        failSave[0] = false;
        rSess.setCurrentUser(rAdmin);
        ModuleController rModCtrl = new ModuleController(rMod, rCw, rTask, rSch, rEx, rUndo, rVal, rPers, rSess, conditionalSave);
        CourseworkController rCwCtrl = new CourseworkController(rCw, rMod, rTask, rProg, rUndo, rVal, rPers, rSess, conditionalSave);
        StudyTaskController rTaskCtrl = new StudyTaskController(rTask, rCw, rUndo, rVal, rSess, conditionalSave);
        com.academicplanner.controller.ExamScheduleController rExCtrl
                = new com.academicplanner.controller.ExamScheduleController(rEx, rMod, rSess, conditionalSave);
        rModCtrl.add("CS5003NI", "DSA", "20");
        Coursework baseCw = rCwCtrl.add("Base CW", "d", "CS5003NI",
                LocalDate.now().plusDays(7).toString(), "4", Priority.MEDIUM, Status.NOT_STARTED);
        rTaskCtrl.add(baseCw.getId(), "Step 1");
        String baseTaskId = rTaskCtrl.listFor(baseCw.getId()).get(0).getId();
        com.academicplanner.model.ExamSchedule baseEx = rExCtrl.add("CS5003NI", "L5C1",
                LocalDate.now().plusDays(14).toString(), "09:00", "11:00", "Hall 1", "");

        // Trigger save failures across add/update/delete
        failSave[0] = true;
        rModCtrl.add("CS5099NI", "Extra", "15");
        rModCtrl.update("CS5003NI", "CS5003NI", "Changed Name", "20");
        rCwCtrl.update(baseCw.getId(), "Mutated CW", "d", "CS5003NI",
                LocalDate.now().plusDays(8).toString(), "9", Priority.HIGH, Status.SUBMITTED);
        rCwCtrl.delete(baseCw.getId());
        rTaskCtrl.update(baseTaskId, "Mutated Step");
        rExCtrl.delete(baseEx.getId());
        failSave[0] = false;

        check("failed module add and update rolled back",
                rMod.findByCode("CS5099NI") == null && "DSA".equals(rMod.findByCode("CS5003NI").getName()),
                rMod.findByCode("CS5003NI").getName());
        check("failed coursework update and delete rolled back",
                rCw.findById(baseCw.getId()) != null
                && "Base CW".equals(rCw.findById(baseCw.getId()).getTitle())
                && rTaskCtrl.listFor(baseCw.getId()).size() == 1,
                rCw.findById(baseCw.getId()).getTitle());
        check("failed study task update and exam delete rolled back",
                "Step 1".equals(rTask.findById(baseTaskId).getTitle()) && rEx.findById(baseEx.getId()) != null,
                rTask.findById(baseTaskId).getTitle());

        // Student blocked from admin-only schedule/exam mutations
        sess.setCurrentUser(stu1);
        boolean stuSchBlocked = false;
        try {
            failingSch.add("CS5001NI", "L5C1", DayOfWeek.TUESDAY, "09:00", "11:00", "R1", "Staff");
        } catch (SecurityException ex) {
            stuSchBlocked = true;
        }
        check("student blocked from teaching schedule add", stuSchBlocked, stuSchBlocked);

        // Queue capacity & order preserved across reload AND delete/undo/redo of recent & older items
        Path qFile = tempDir().resolve("queue-reload.csv");
        AppContext qCtx = new AppContext(new PersistenceService(qFile));
        qCtx.loadAll();
        signInTestAdmin(qCtx);
        for (int i = 1; i <= 7; i++) {
            qCtx.getCourseworkController().add("Item " + i, "d", "CS5003NI",
                    LocalDate.now().plusDays(i).toString(), "2", Priority.LOW, Status.NOT_STARTED);
        }
        AppContext qReloaded = new AppContext(new PersistenceService(qFile));
        qReloaded.loadAll();
        List<Coursework> recentReloaded = qReloaded.getCourseworkRepository().getRecentNewestFirst();
        check("recent queue bounded at 5 and newest-first after reload",
                recentReloaded.size() == 5 && "Item 7".equals(recentReloaded.get(0).getTitle()),
                recentReloaded.size() + " / " + (recentReloaded.isEmpty() ? "empty" : recentReloaded.get(0).getTitle()));

        // Recent feed now holds newest-first: [Item 7, Item 6, Item 5, Item 4, Item 3]
        // 1) Delete a recent item in the middle (Item 5), then undo -> redo -> undo
        String beforeRecentOrder = cwTitles(qCtx.getCourseworkRepository().getRecentNewestFirst());
        Coursework item5 = findCwByTitle(qCtx.getCourseworkRepository(), "Item 5");
        qCtx.getCourseworkController().delete(item5.getId());
        qCtx.getCourseworkController().undo();
        String afterUndoRecent = cwTitles(qCtx.getCourseworkRepository().getRecentNewestFirst());
        qCtx.getCourseworkController().redo();
        qCtx.getCourseworkController().undo();
        String afterRepeatedUndo = cwTitles(qCtx.getCourseworkRepository().getRecentNewestFirst());
        check("undo/redo of recent item restores exact queue ordering and capacity",
                beforeRecentOrder.equals(afterUndoRecent) && beforeRecentOrder.equals(afterRepeatedUndo)
                && qCtx.getCourseworkRepository().getRecentNewestFirst().size() == 5,
                beforeRecentOrder + " vs " + afterRepeatedUndo);

        // 2) Delete an older item NOT in the recent queue (Item 1), then undo -> order unchanged
        Coursework item1 = findCwByTitle(qCtx.getCourseworkRepository(), "Item 1");
        qCtx.getCourseworkController().delete(item1.getId());
        qCtx.getCourseworkController().undo();
        String afterOldUndo = cwTitles(qCtx.getCourseworkRepository().getRecentNewestFirst());
        check("undo of older non-recent item does not alter recent queue",
                beforeRecentOrder.equals(afterOldUndo)
                && qCtx.getCourseworkRepository().findById(item1.getId()) != null,
                afterOldUndo);
    }

    private static void queueUndoAndCsvCleanupTests() throws Exception {
        final boolean[] failSave = {false};
        Runnable conditionalSave = () -> {
            if (failSave[0]) {
                throw new IllegalStateException(new IOException("simulated disk failure"));
            }
        };
        com.academicplanner.repository.ModuleRepository modRepo = new com.academicplanner.repository.ModuleRepository();
        CourseworkRepository cwRepo = new CourseworkRepository();
        StudyTaskRepository taskRepo = new StudyTaskRepository();
        com.academicplanner.repository.TeachingScheduleRepository schRepo
                = new com.academicplanner.repository.TeachingScheduleRepository();
        com.academicplanner.repository.ExamScheduleRepository exRepo
                = new com.academicplanner.repository.ExamScheduleRepository();
        com.academicplanner.repository.CourseworkProgressRepository progRepo
                = new com.academicplanner.repository.CourseworkProgressRepository();
        com.academicplanner.repository.UndoManager undoMgr = new com.academicplanner.repository.UndoManager();
        ValidationService val = new ValidationService();
        com.academicplanner.controller.SessionContext sess = new com.academicplanner.controller.SessionContext();
        sess.setCurrentUser(new User("adm", "adm", "Admin", "h", "s", Role.ADMIN, true));
        PersistenceService pers = new PersistenceService(tempDir().resolve("unused-reg.csv"));

        final List<String> dataMsgs = new ArrayList<>();
        final List<String> errorMsgs = new ArrayList<>();
        com.academicplanner.controller.AppListener spy = new com.academicplanner.controller.AppListener() {
            @Override
            public void dataChanged(String message) {
                dataMsgs.add(message);
            }

            @Override
            public void error(String message) {
                errorMsgs.add(message);
            }
        };

        ModuleController modCtrl = new ModuleController(modRepo, cwRepo, taskRepo, schRepo, exRepo,
                undoMgr, val, pers, sess, conditionalSave);
        CourseworkController cwCtrl = new CourseworkController(cwRepo, modRepo, taskRepo, progRepo,
                undoMgr, val, pers, sess, conditionalSave);
        StudyTaskController taskCtrl = new StudyTaskController(taskRepo, cwRepo, undoMgr, val, sess, conditionalSave);
        modCtrl.setListener(spy);
        cwCtrl.setListener(spy);
        taskCtrl.setListener(spy);

        modCtrl.add("CS5003NI", "DSA", "20");
        for (int i = 1; i <= 7; i++) {
            cwCtrl.add("CW " + i, "d", "CS5003NI", LocalDate.now().plusDays(i).toString(),
                    "3", Priority.MEDIUM, Status.NOT_STARTED);
        }
        // Recent queue newest-first: [CW 7, CW 6, CW 5, CW 4, CW 3]; CW 5 is index 2
        Coursework cw5 = findCwByTitle(cwRepo, "CW 5");
        String cw5Id = cw5.getId();

        // 1. Update + failed update rollback + undo/redo edit + delete keep recent queue synchronized
        cwCtrl.update(cw5Id, "CW 5 Updated", "d2", "CS5003NI",
                LocalDate.now().plusDays(5).toString(), "7", Priority.HIGH, Status.IN_PROGRESS);
        List<Coursework> recentAfterEdit = cwRepo.getRecentNewestFirst();
        check("recent queue reflects updated title at original position",
                recentAfterEdit.size() == 5
                && cw5Id.equals(recentAfterEdit.get(2).getId())
                && "CW 5 Updated".equals(recentAfterEdit.get(2).getTitle())
                && cwRepo.findById(cw5Id) == recentAfterEdit.get(2),
                cwTitles(recentAfterEdit));

        failSave[0] = true;
        cwCtrl.update(cw5Id, "CW 5 Failed", "d3", "CS5003NI",
                LocalDate.now().plusDays(6).toString(), "8", Priority.LOW, Status.SUBMITTED);
        failSave[0] = false;
        check("failed update rollback restores recent queue entry as well as list entry",
                "CW 5 Updated".equals(cwRepo.findById(cw5Id).getTitle())
                && "CW 5 Updated".equals(cwRepo.getRecentNewestFirst().get(2).getTitle()),
                cwTitles(cwRepo.getRecentNewestFirst()));

        cwCtrl.undo(); // back to CW 5
        cwCtrl.delete(cw5Id);
        boolean cw5StillInRecent = false;
        for (Coursework c : cwRepo.getRecentNewestFirst()) {
            if (cw5Id.equals(c.getId())) {
                cw5StillInRecent = true;
            }
        }
        check("delete after edit undo removes item from recent queue by ID",
                cwRepo.findById(cw5Id) == null && !cw5StillInRecent && cwRepo.getRecentNewestFirst().size() == 4,
                cwTitles(cwRepo.getRecentNewestFirst()));
        cwCtrl.undo(); // restore CW 5 -> queue back to 5

        // 2. Undo/redo save-failure safety across StudyTask, Coursework, Module
        undoMgr.clear();
        cwCtrl.add("Task2 CW", "desc", "CS5003NI", LocalDate.now().plusDays(9).toString(),
                "5", Priority.HIGH, Status.IN_PROGRESS);
        Coursework t2Cw = findCwByTitle(cwRepo, "Task2 CW");
        taskCtrl.add(t2Cw.getId(), "Task2 Step");
        String t2TaskId = taskCtrl.listFor(t2Cw.getId()).get(0).getId();

        dataMsgs.clear();
        errorMsgs.clear();
        failSave[0] = true;
        cwCtrl.undo();
        check("study task undo failure rolls back, preserves stack, and reports error cleanly",
                taskRepo.findById(t2TaskId) != null && undoMgr.canUndo() && !undoMgr.canRedo()
                && !errorMsgs.isEmpty() && dataMsgs.contains("Save failed; changes were reverted."),
                dataMsgs + " / err=" + errorMsgs.size());
        failSave[0] = false;
        cwCtrl.undo(); // retry undo cleanly
        failSave[0] = true;
        cwCtrl.redo();
        check("study task redo failure rolls back and keeps redo stack",
                taskRepo.findById(t2TaskId) == null && undoMgr.canRedo() && !errorMsgs.isEmpty(),
                "canRedo=" + undoMgr.canRedo());
        failSave[0] = false;
        cwCtrl.redo(); // redo succeeds

        modCtrl.update("CS5003NI", "CS5099NI", "DSA Renamed", "20");
        failSave[0] = true;
        cwCtrl.undo();
        check("module edit undo failure restores renamed code and cascade",
                modRepo.findByCode("CS5099NI") != null
                && "CS5099NI".equals(cwRepo.findById(t2Cw.getId()).getModuleCode())
                && undoMgr.canUndo(),
                cwRepo.findById(t2Cw.getId()).getModuleCode());
        failSave[0] = false;

        // 3. CsvStore temp-file cleanup on mid-write and move failure
        Path csvDir = tempDir();
        Path protectedFile = csvDir.resolve("protected.csv");
        Path tempSibling = csvDir.resolve("protected.csv.tmp");
        String baselineCsv = "# Academic Planner data v2\nMODULE,CS5001NI,Networks,20\n";
        Files.write(protectedFile, baselineCsv.getBytes(StandardCharsets.UTF_8));
        CsvStore csvStore = new CsvStore(protectedFile);

        boolean writeFailed = false;
        try {
            csvStore.save(java.util.Collections.singletonList((Module) null),
                    java.util.Collections.emptyList(), java.util.Collections.emptyList());
        } catch (NullPointerException ex) {
            writeFailed = true;
        }
        check("mid-write csv save failure cleans .tmp and keeps original data",
                writeFailed && !Files.exists(tempSibling)
                && baselineCsv.equals(new String(Files.readAllBytes(protectedFile), StandardCharsets.UTF_8)),
                "tmpExists=" + Files.exists(tempSibling));

        // Portable cross-platform move failure: non-empty directory at target path
        Path dirTarget = csvDir.resolve("dir-target.csv");
        Path dirTempSibling = csvDir.resolve("dir-target.csv.tmp");
        Files.createDirectories(dirTarget);
        Files.write(dirTarget.resolve("keep.txt"), "keep".getBytes(StandardCharsets.UTF_8));
        CsvStore dirStore = new CsvStore(dirTarget);
        boolean moveFailed = false;
        try {
            dirStore.save(java.util.Collections.singletonList(new Module("CS9999NI", "New", 20)),
                    java.util.Collections.emptyList(), java.util.Collections.emptyList());
        } catch (IOException ex) {
            moveFailed = true;
        }
        check("move failure cleans .tmp and preserves original target",
                moveFailed && !Files.exists(dirTempSibling)
                && Files.exists(dirTarget.resolve("keep.txt")),
                "moveFailed=" + moveFailed + ",tmpExists=" + Files.exists(dirTempSibling));
    }

    private static void undoUiSyncAndAdminRegTests() throws Exception {
        AppContext context = new AppContext(new PersistenceService(tempDir().resolve("sync.csv")));
        signInTestAdmin(context);
        final boolean[] seenUndoAfterMod = {false};
        final boolean[] seenUndoAfterCw = {false};
        final boolean[] seenUndoAfterTask = {false};
        final String[] phase = {""};
        context.setListener(new com.academicplanner.controller.AppListener() {
            @Override
            public void dataChanged(String message) {
                if ("mod".equals(phase[0])) {
                    seenUndoAfterMod[0] = context.getUndoManager().canUndo();
                } else if ("cw".equals(phase[0])) {
                    seenUndoAfterCw[0] = context.getUndoManager().canUndo();
                } else if ("task".equals(phase[0])) {
                    seenUndoAfterTask[0] = context.getUndoManager().canUndo();
                }
            }

            @Override
            public void error(String message) {
            }
        });

        phase[0] = "mod";
        context.getModuleController().add("CS5098", "Sync Check", "15");
        check("listener sees canUndo immediately after module add", seenUndoAfterMod[0], seenUndoAfterMod[0]);

        phase[0] = "cw";
        Coursework cw = context.getCourseworkController().add(
                "Sync CW", "Desc", "CS5098", "2027-06-15", "6", Priority.MEDIUM, Status.NOT_STARTED);
        check("listener sees canUndo immediately after coursework add", seenUndoAfterCw[0], seenUndoAfterCw[0]);

        context.getStudyTaskController().add(cw.getId(), "Step 1");
        String taskId = context.getStudyTaskController().listFor(cw.getId()).get(0).getId();
        context.getUndoManager().clear();
        phase[0] = "task";
        context.getStudyTaskController().toggle(taskId);
        check("listener sees canUndo immediately after task toggle", seenUndoAfterTask[0], seenUndoAfterTask[0]);

        Path adminAuthFile = tempDir().resolve("admin-auth.csv");
        AppContext authCtx = new AppContext(new PersistenceService(adminAuthFile));
        User admin = authCtx.getAuthService().setupInitialAdmin(
                "teacher1", "Dr. Teacher", "Secret12!".toCharArray(), "Secret12!".toCharArray(), authCtx::saveAll);
        boolean rejectedSecondAdmin = false;
        try {
            authCtx.getAuthService().setupInitialAdmin(
                    "teacher2", "Second", "Secret12!".toCharArray(), "Secret12!".toCharArray(), authCtx::saveAll);
        } catch (ValidationException ex) {
            rejectedSecondAdmin = ex.getMessage().toLowerCase().contains("already");
        }
        AppContext reloadedAuth = new AppContext(new PersistenceService(adminAuthFile));
        reloadedAuth.loadAll();
        User loggedBackIn = reloadedAuth.getAuthService().login(
                "teacher1", "Secret12!".toCharArray(), Role.ADMIN);
        check("initial admin setup persists, blocks second admin, and logs in after reload",
                admin != null && authCtx.getSessionContext().isAdmin()
                && rejectedSecondAdmin && loggedBackIn.getRole() == Role.ADMIN,
                "admin=" + (admin != null) + ",rejectedSecond=" + rejectedSecondAdmin
                + ",reloadedRole=" + loggedBackIn.getRole());

        if (!java.awt.GraphicsEnvironment.isHeadless()) {
            final boolean[] uiChecks = {false, false};
            javax.swing.SwingUtilities.invokeAndWait(() -> {
                AppContext uiFresh = new AppContext(new PersistenceService(tempDir().resolve("ui-fresh.csv")));
                com.academicplanner.view.AuthPanel freshPanel = new com.academicplanner.view.AuthPanel(uiFresh, u -> {});
                List<javax.swing.JButton> regBtns = new ArrayList<>();
                collectButtonsByText(freshPanel, "Register", regBtns);
                uiChecks[0] = regBtns.size() == 2 && regBtns.get(0).isVisible() && regBtns.get(0).isEnabled()
                        && regBtns.get(1).isVisible();

                try {
                    uiFresh.getAuthService().setupInitialAdmin(
                            "adm_ui", "Admin UI", "Secret12!".toCharArray(), "Secret12!".toCharArray(), uiFresh::saveAll);
                } catch (ValidationException ex) {
                    throw new RuntimeException(ex);
                }
                freshPanel.showRoleSelection();
                uiChecks[1] = !regBtns.get(0).isVisible() && !regBtns.get(0).isEnabled()
                        && regBtns.get(1).isVisible() && regBtns.get(1).isEnabled();
            });
            check("AuthPanel closes Admin Register after setup while keeping Student Register",
                    uiChecks[0] && uiChecks[1],
                    "before=" + uiChecks[0] + ",after=" + uiChecks[1]);
        }
    }

    private static void saveFailureUiContractTests() throws Exception {
        final boolean[] failSave = {false};
        ModuleRepository modRepo = new ModuleRepository();
        CourseworkRepository cwRepo = new CourseworkRepository();
        StudyTaskRepository taskRepo = new StudyTaskRepository();
        com.academicplanner.repository.TeachingScheduleRepository ttRepo
                = new com.academicplanner.repository.TeachingScheduleRepository();
        com.academicplanner.repository.ExamScheduleRepository exRepo
                = new com.academicplanner.repository.ExamScheduleRepository();
        com.academicplanner.repository.CourseworkProgressRepository progRepo
                = new com.academicplanner.repository.CourseworkProgressRepository();
        com.academicplanner.repository.UndoManager undoMgr = new com.academicplanner.repository.UndoManager();
        ValidationService val = new ValidationService();
        com.academicplanner.controller.SessionContext sess = new com.academicplanner.controller.SessionContext();
        sess.setCurrentUser(new User("adm", "adm", "Admin", "h", "s", Role.ADMIN, true));
        PersistenceService ps = new PersistenceService(tempDir().resolve("contract.csv"));

        Runnable saveHook = () -> {
            if (failSave[0]) {
                throw new IllegalStateException(new IOException("Simulated disk write failure"));
            }
        };

        ModuleController modCtrl = new ModuleController(
                modRepo, cwRepo, taskRepo, ttRepo, exRepo, undoMgr, val, ps, sess, saveHook);
        CourseworkController cwCtrl = new CourseworkController(
                cwRepo, modRepo, taskRepo, progRepo, undoMgr, val, ps, sess, saveHook);
        StudyTaskController taskCtrl = new StudyTaskController(
                taskRepo, cwRepo, undoMgr, val, sess, saveHook);
        com.academicplanner.controller.TeachingScheduleController ttCtrl =
                new com.academicplanner.controller.TeachingScheduleController(ttRepo, modRepo, sess, saveHook);
        com.academicplanner.controller.ExamScheduleController exCtrl =
                new com.academicplanner.controller.ExamScheduleController(exRepo, modRepo, sess, saveHook);

        // Seed normal saved baseline records
        check("normal module add returns true", modCtrl.add("CS5001", "Baseline Mod", "20"), true);
        Coursework baseCw = cwCtrl.add("Base CW", "Desc", "CS5001",
                LocalDate.now().plusDays(10).toString(), "6", Priority.MEDIUM, Status.NOT_STARTED);
        check("normal coursework add returns entity", baseCw != null, baseCw != null);
        check("normal study task add returns true", taskCtrl.add(baseCw.getId(), "Base Task"), true);
        String baseTaskId = taskCtrl.listFor(baseCw.getId()).get(0).getId();
        com.academicplanner.model.TeachingSchedule baseTt = ttCtrl.add(
                "CS5001", "L2C1", java.time.DayOfWeek.MONDAY, "09:00", "11:00", "LT1", "Dr. A");
        check("normal timetable add returns entity", baseTt != null, baseTt != null);
        com.academicplanner.model.ExamSchedule baseEx = exCtrl.add(
                "CS5001", "L2C1", LocalDate.now().plusDays(30).toString(), "10:00", "12:00", "Hall A", "Closed");
        check("normal exam add returns entity", baseEx != null, baseEx != null);

        undoMgr.clear();
        // Now simulate disk failure for all add/update mutations
        failSave[0] = true;

        boolean modAddOk = modCtrl.add("CS5999", "Should Fail", "15");
        boolean modUpdOk = modCtrl.update("CS5001", "CS5001", "Mutated Name", "10");
        check("module add/update failure returns false, rolls back, and keeps undo empty",
                !modAddOk && !modUpdOk && modRepo.size() == 1
                && "Baseline Mod".equals(modRepo.findByCode("CS5001").getName())
                && !undoMgr.canUndo(),
                "modAddOk=" + modAddOk + ",modUpdOk=" + modUpdOk + ",size=" + modRepo.size());

        Coursework cwAddRes = cwCtrl.add("Fail CW", "Desc", "CS5001",
                LocalDate.now().plusDays(15).toString(), "4", Priority.LOW, Status.NOT_STARTED);
        boolean cwUpdOk = cwCtrl.update(baseCw.getId(), "Mutated CW", "Desc2", "CS5001",
                LocalDate.now().plusDays(15).toString(), "9", Priority.HIGH, Status.SUBMITTED);
        check("coursework add/update failure rolls back and keeps undo empty",
                cwAddRes == null && !cwUpdOk && cwRepo.size() == 1
                && "Base CW".equals(cwRepo.findById(baseCw.getId()).getTitle())
                && !undoMgr.canUndo(),
                "cwAdd=" + (cwAddRes != null) + ",cwUpdOk=" + cwUpdOk);

        boolean taskAddOk = taskCtrl.add(baseCw.getId(), "Fail Task");
        boolean taskUpdOk = taskCtrl.update(baseTaskId, "Mutated Task");
        check("study task add/update failure returns false, rolls back, and keeps undo empty",
                !taskAddOk && !taskUpdOk && taskCtrl.listFor(baseCw.getId()).size() == 1
                && "Base Task".equals(taskRepo.findById(baseTaskId).getTitle())
                && !undoMgr.canUndo(),
                "taskAddOk=" + taskAddOk + ",taskUpdOk=" + taskUpdOk);

        com.academicplanner.model.TeachingSchedule ttAddRes = ttCtrl.add(
                "CS5001", "L2C2", java.time.DayOfWeek.TUESDAY, "11:00", "13:00", "LT2", "Dr. B");
        boolean ttUpdOk = ttCtrl.update(baseTt.getId(), "CS5001", "L2C1",
                java.time.DayOfWeek.MONDAY, "09:00", "11:00", "MutatedRoom", "Dr. A");
        check("timetable add/update failure returns null/false and rolls back",
                ttAddRes == null && !ttUpdOk && ttRepo.getAll().size() == 1
                && "LT1".equals(ttRepo.findById(baseTt.getId()).getRoom()),
                "ttAdd=" + (ttAddRes != null) + ",ttUpdOk=" + ttUpdOk);

        com.academicplanner.model.ExamSchedule exAddRes = exCtrl.add(
                "CS5001", "L2C2", LocalDate.now().plusDays(35).toString(), "13:00", "15:00", "Hall B", "Open");
        boolean exUpdOk = exCtrl.update(baseEx.getId(), "CS5001", "L2C1",
                LocalDate.now().plusDays(30).toString(), "10:00", "12:00", "MutatedHall", "Closed");
        check("exam add/update failure returns null/false and rolls back",
                exAddRes == null && !exUpdOk && exRepo.getAll().size() == 1
                && "Hall A".equals(exRepo.findById(baseEx.getId()).getVenue()),
                "exAdd=" + (exAddRes != null) + ",exUpdOk=" + exUpdOk);

        // Verify Swing forms preserve input and do not claim success on persistence failure
        if (!java.awt.GraphicsEnvironment.isHeadless()) {
            final boolean[] uiPreserved = {false, false, false};
            AppContext uiCtx = new AppContext(new PersistenceService(tempDir().resolve("ui-fail.csv")) {
                @Override
                public void save(ModuleRepository m, CourseworkRepository c, StudyTaskRepository s,
                                 com.academicplanner.repository.UserRepository u,
                                 com.academicplanner.repository.TeachingScheduleRepository t,
                                 com.academicplanner.repository.ExamScheduleRepository e,
                                 com.academicplanner.repository.CourseworkProgressRepository p) throws IOException {
                    if (failSave[0]) {
                        throw new IOException("Simulated UI disk failure");
                    }
                    super.save(m, c, s, u, t, e, p);
                }
            });
            failSave[0] = false;
            uiCtx.getSessionContext().setCurrentUser(
                    new User("adm2", "adm2", "Admin 2", "h", "s", Role.ADMIN, true));
            uiCtx.getModuleController().add("CS5002", "UI Mod", "15");
            uiCtx.getCourseworkController().add("UI CW", "Desc", "CS5002",
                    LocalDate.now().plusDays(7).toString(), "5", Priority.MEDIUM, Status.NOT_STARTED);

            failSave[0] = true;
            javax.swing.SwingUtilities.invokeAndWait(() -> {
                try {
                    com.academicplanner.view.ModulePanel mp = new com.academicplanner.view.ModulePanel(uiCtx);
                    java.lang.reflect.Field cf = com.academicplanner.view.ModulePanel.class.getDeclaredField("codeField");
                    java.lang.reflect.Field ml = com.academicplanner.view.ModulePanel.class.getDeclaredField("messageLabel");
                    cf.setAccessible(true);
                    ml.setAccessible(true);
                    ((javax.swing.JTextField) cf.get(mp)).setText("CS5998");
                    java.lang.reflect.Field nf = com.academicplanner.view.ModulePanel.class.getDeclaredField("nameField");
                    java.lang.reflect.Field cr = com.academicplanner.view.ModulePanel.class.getDeclaredField("creditsField");
                    nf.setAccessible(true);
                    cr.setAccessible(true);
                    ((javax.swing.JTextField) nf.get(mp)).setText("Preserved Name");
                    ((javax.swing.JTextField) cr.get(mp)).setText("15");
                    java.lang.reflect.Method sm = com.academicplanner.view.ModulePanel.class.getDeclaredMethod("saveModule", boolean.class);
                    sm.setAccessible(true);
                    sm.invoke(mp, false);
                    String msg = ((javax.swing.JLabel) ml.get(mp)).getText();
                    uiPreserved[0] = "CS5998".equals(((javax.swing.JTextField) cf.get(mp)).getText())
                            && msg != null && !msg.contains("added") && msg.toLowerCase().contains("fail");

                    com.academicplanner.view.CourseworkFormDialog dlg =
                            new com.academicplanner.view.CourseworkFormDialog(null, uiCtx, null);
                    java.lang.reflect.Field tf = com.academicplanner.view.CourseworkFormDialog.class.getDeclaredField("titleField");
                    java.lang.reflect.Field df = com.academicplanner.view.CourseworkFormDialog.class.getDeclaredField("dueDateField");
                    java.lang.reflect.Field hf = com.academicplanner.view.CourseworkFormDialog.class.getDeclaredField("hoursField");
                    tf.setAccessible(true);
                    df.setAccessible(true);
                    hf.setAccessible(true);
                    ((javax.swing.JTextField) tf.get(dlg)).setText("Keep Typed Title");
                    ((javax.swing.JTextField) df.get(dlg)).setText(LocalDate.now().plusDays(8).toString());
                    ((javax.swing.JTextField) hf.get(dlg)).setText("4");
                    java.lang.reflect.Method as = com.academicplanner.view.CourseworkFormDialog.class.getDeclaredMethod("attemptSave");
                    as.setAccessible(true);
                    as.invoke(dlg);
                    uiPreserved[1] = !dlg.isSaved()
                            && "Keep Typed Title".equals(((javax.swing.JTextField) tf.get(dlg)).getText());
                    dlg.dispose();

                    com.academicplanner.view.StudyTaskPanel stp = new com.academicplanner.view.StudyTaskPanel(uiCtx);
                    stp.refresh();
                    java.lang.reflect.Field ntf = com.academicplanner.view.StudyTaskPanel.class.getDeclaredField("newTaskField");
                    java.lang.reflect.Field sml = com.academicplanner.view.StudyTaskPanel.class.getDeclaredField("messageLabel");
                    ntf.setAccessible(true);
                    sml.setAccessible(true);
                    ((javax.swing.JTextField) ntf.get(stp)).setText("Keep Task Text");
                    java.lang.reflect.Method at = com.academicplanner.view.StudyTaskPanel.class.getDeclaredMethod("addTask");
                    at.setAccessible(true);
                    at.invoke(stp);
                    String smsg = ((javax.swing.JLabel) sml.get(stp)).getText();
                    uiPreserved[2] = "Keep Task Text".equals(((javax.swing.JTextField) ntf.get(stp)).getText())
                            && smsg != null && !smsg.contains("added") && smsg.toLowerCase().contains("fail");
                } catch (Exception ex) {
                    throw new RuntimeException(ex);
                }
            });
            check("Swing forms preserve entered input and avoid false success on save failure",
                    uiPreserved[0] && uiPreserved[1] && uiPreserved[2],
                    uiPreserved[0] + "," + uiPreserved[1] + "," + uiPreserved[2]);
        }
    }

    private static void strictDateValidationTests() throws Exception {
        boolean feb30Rejected = false;
        try {
            com.academicplanner.util.DateUtils.parse("2027-02-30");
        } catch (java.time.format.DateTimeParseException ex) {
            feb30Rejected = true;
        }
        check("DateUtils rejects impossible 2027-02-30 without adjusting", feb30Rejected, feb30Rejected);

        boolean nonLeapFeb29Rejected = false;
        try {
            com.academicplanner.util.DateUtils.parse("2025-02-29");
        } catch (java.time.format.DateTimeParseException ex) {
            nonLeapFeb29Rejected = true;
        }
        check("DateUtils rejects non-leap 2025-02-29", nonLeapFeb29Rejected, nonLeapFeb29Rejected);

        LocalDate leap = com.academicplanner.util.DateUtils.parse("2024-02-29");
        LocalDate ordinary = com.academicplanner.util.DateUtils.parse(LocalDate.now().plusDays(14).toString());
        check("DateUtils parses valid leap date 2024-02-29 and ordinary date",
                leap.equals(LocalDate.of(2024, 2, 29)) && ordinary != null
                && "2024-02-29".equals(com.academicplanner.util.DateUtils.format(leap)),
                leap);

        AppContext ctx = new AppContext(new PersistenceService(tempDir().resolve("strict-dates.csv")));
        signInTestAdmin(ctx);
        ctx.getModuleController().add("CS5003NI", "DSA", "20");

        expectValidation("coursework validation rejects 2027-02-30",
                () -> ctx.getCourseworkController().add(
                        "Impossible CW", "Desc", "CS5003NI", "2027-02-30", "4",
                        Priority.MEDIUM, Status.NOT_STARTED),
                "yyyy-mm-dd");
        expectValidation("coursework validation rejects 2025-02-29",
                () -> ctx.getCourseworkController().add(
                        "NonLeap CW", "Desc", "CS5003NI", "2025-02-29", "4",
                        Priority.MEDIUM, Status.NOT_STARTED),
                "yyyy-mm-dd");
        expectValidation("exam validation rejects 2027-02-30",
                () -> ctx.getExamScheduleController().add(
                        "CS5003NI", "L2C1", "2027-02-30", "09:00", "11:00", "Hall A", "Closed"),
                "yyyy-mm-dd");
        expectValidation("exam validation rejects 2025-02-29",
                () -> ctx.getExamScheduleController().add(
                        "CS5003NI", "L2C1", "2025-02-29", "09:00", "11:00", "Hall A", "Closed"),
                "yyyy-mm-dd");

        Path badDateCsv = tempDir().resolve("bad-date.csv");
        String badCsv = "# Academic Planner data v2\n"
                + "MODULE,CS5003NI,DSA,20\n"
                + "COURSEWORK,cw1,Bad Date,Desc,CS5003NI,2027-02-30,5,HIGH,NOT_STARTED,2026-12-01 10:00:00\n";
        Files.write(badDateCsv, badCsv.getBytes(StandardCharsets.UTF_8));
        boolean csvRejectedWithLine = false;
        try {
            new AppContext(new PersistenceService(badDateCsv)).loadAll();
        } catch (IOException ex) {
            csvRejectedWithLine = ex.getMessage() != null && ex.getMessage().contains("line 3");
        }
        check("CSV load rejects impossible stored date 2027-02-30 with line number",
                csvRejectedWithLine, csvRejectedWithLine);
    }

    private static void credentialValidationTests() throws Exception {
        check("verifyPassword returns false on invalid Base64 hash/salt",
                !com.academicplanner.service.AuthService.verifyPassword(
                        "secret123".toCharArray(), "not-base64!", "bad!salt")
                && !com.academicplanner.service.AuthService.verifyPassword(
                        "secret123".toCharArray(), "AAAA", "BBBB"),
                "handled safely");

        Path badHashCsv = tempDir().resolve("bad-hash.csv");
        String csvBadHash = "# Academic Planner data v2\n"
                + "USER,u1,stu1,Student,not-valid-base64!,AAAAAAAAAAAAAAAAAAAAAA==,STUDENT,true\n";
        Files.write(badHashCsv, csvBadHash.getBytes(StandardCharsets.UTF_8));
        boolean rejectedBadHash = false;
        try {
            new AppContext(new PersistenceService(badHashCsv)).loadAll();
        } catch (IOException ex) {
            rejectedBadHash = ex.getMessage() != null && ex.getMessage().contains("line 2");
        }
        check("CSV load rejects malformed Base64 password hash with line number",
                rejectedBadHash, rejectedBadHash);

        Path badSaltLenCsv = tempDir().resolve("bad-salt-len.csv");
        String validHash = com.academicplanner.service.AuthService.hashPassword(
                "secret123".toCharArray(), new byte[com.academicplanner.service.AuthService.SALT_BYTES]);
        String csvBadSaltLen = "# Academic Planner data v2\n"
                + "USER,u1,stu1,Student," + validHash + ",AAAA,STUDENT,true\n";
        Files.write(badSaltLenCsv, csvBadSaltLen.getBytes(StandardCharsets.UTF_8));
        boolean rejectedBadSaltLen = false;
        try {
            new AppContext(new PersistenceService(badSaltLenCsv)).loadAll();
        } catch (IOException ex) {
            rejectedBadSaltLen = ex.getMessage() != null && ex.getMessage().contains("line 2");
        }
        check("CSV load rejects wrong-length salt with line number",
                rejectedBadSaltLen, rejectedBadSaltLen);
    }

    private static void collectButtonsByText(java.awt.Container root, String text, List<javax.swing.JButton> out) {
        for (java.awt.Component c : root.getComponents()) {
            if (c instanceof javax.swing.JButton && text.equals(((javax.swing.JButton) c).getText())) {
                out.add((javax.swing.JButton) c);
            }
            if (c instanceof java.awt.Container) {
                collectButtonsByText((java.awt.Container) c, text, out);
            }
        }
    }

    private static Coursework findCwByTitle(CourseworkRepository repo, String title) {
        for (Coursework c : repo.getAll()) {
            if (title.equals(c.getTitle())) {
                return c;
            }
        }
        return null;
    }

    private static String cwTitles(List<Coursework> items) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(items.get(i).getTitle());
        }
        return sb.toString();
    }

    private static void signInTestAdmin(AppContext context) {
        context.getSessionContext().setCurrentUser(
                new User("test-admin", "test-admin", "Test Admin", "hash", "salt", Role.ADMIN, true));
    }

    // -------------------------------------------------------------- utilities
    private static Coursework sample(String title) {
        return new Coursework(title.toLowerCase().replace(' ', '-'), title, "", "CS5003NI",
                LocalDate.now().plusDays(5), 3, com.academicplanner.model.Priority.MEDIUM,
                Status.NOT_STARTED, LocalDateTime.now());
    }

    private static Path tempDir() {
        try {
            return Files.createTempDirectory("academic-planner-test");
        } catch (IOException ex) {
            throw new IllegalStateException("Could not create a temporary directory", ex);
        }
    }

    private interface Action {

        void execute() throws Exception;
    }

    private static void expectValidation(String name, Action action, String expectedFragment) {
        try {
            action.execute();
            fail(name + " (no exception thrown)");
        } catch (ValidationException ex) {
            String message = ex.getMessage() == null ? "" : ex.getMessage();
            check(name, message.toLowerCase().contains(expectedFragment.toLowerCase()), message);
        } catch (Exception ex) {
            fail(name + " (unexpected " + ex.getClass().getSimpleName() + ": " + ex.getMessage() + ")");
        }
    }

    private static void check(String name, boolean condition, Object actual) {
        if (condition) {
            passed++;
            System.out.println("PASS  " + name);
        } else {
            failed++;
            System.out.println("FAIL  " + name + "  (actual: " + actual + ")");
            failures.append("  - ").append(name).append(" (actual: ").append(actual).append(")\n");
        }
    }

    private static void expectRejected(String name, Action action, String expectedFragment) {
        try {
            action.execute();
            fail(name + " (no exception thrown)");
        } catch (IllegalArgumentException ex) {
            String message = ex.getMessage() == null ? "" : ex.getMessage();
            check(name, message.toLowerCase().contains(expectedFragment.toLowerCase()), message);
        } catch (Exception ex) {
            fail(name + " (unexpected " + ex.getClass().getSimpleName() + ": " + ex.getMessage() + ")");
        }
    }

    private static String titles(List<StudyTask> tasks) {
        StringBuilder text = new StringBuilder();
        for (StudyTask task : tasks) {
            if (text.length() > 0) {
                text.append(", ");
            }
            text.append(task.getTitle());
        }
        return text.toString();
    }

    private static List<String> ids(List<StudyTask> tasks) {
        List<String> result = new ArrayList<>();
        for (StudyTask task : tasks) {
            result.add(task.getId());
        }
        return result;
    }

    private static void fail(String name) {
        failed++;
        System.out.println("FAIL  " + name);
        failures.append("  - ").append(name).append("\n");
    }
}
