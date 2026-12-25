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
 * <p>Run with {@code ant test}. A successful check prints {@code PASS} and the test
 * name; a failing check prints {@code FAIL}, the test name and the actual observed
 * value, and the process exits non-zero so the Ant build stops. The output file is
 * the test evidence for the report.</p>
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
        boolean threwOnUnsorted = false;
        try {
            SearchSortService.binarySearchByTitle(unsorted, "Alpha");
        } catch (IllegalStateException ex) {
            threwOnUnsorted = true;
        }
        check("binary search rejects unsorted input", threwOnUnsorted, threwOnUnsorted);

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

    /** Suppresses the unused-directory warning helper used during development. */
    @SuppressWarnings("unused")
    private static int countFiles(Path dir) throws IOException {
        int count = 0;
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir)) {
            for (Path ignored : stream) {
                count++;
            }
        }
        return count;
    }
}
