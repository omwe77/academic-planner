package com.campusflow.tests;

import com.campusflow.controller.AppContext;
import com.campusflow.controller.CourseworkController;
import com.campusflow.controller.ModuleController;
import com.campusflow.model.Coursework;
import com.campusflow.model.Module;
import com.campusflow.model.Status;
import com.campusflow.repository.CourseworkRepository;
import com.campusflow.repository.ModuleRepository;
import com.campusflow.repository.StudyTaskRepository;
import com.campusflow.service.CsvStore;
import com.campusflow.service.PersistenceService;
import com.campusflow.service.SeedData;
import com.campusflow.service.ValidationException;
import com.campusflow.service.ValidationService;
import com.campusflow.util.CsvUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Dependency-free test harness.
 *
 * <p>Run with {@code ant test}. Every check prints PASS or FAIL with the actual
 * observed value, and the process exits non-zero when anything fails, so the Ant
 * build stops. The output file is the test evidence for the report.</p>
 */
public final class TestRunner {

    private static int passed;
    private static int failed;
    private static final StringBuilder failures = new StringBuilder();

    private TestRunner() {
    }

    public static void main(String[] args) {
        System.out.println("CampusFlow test harness (Milestone 1)");
        System.out.println("Date: " + LocalDateTime.now());
        System.out.println("Java: " + System.getProperty("java.version"));
        System.out.println("------------------------------------------------------------");

        run("validation", TestRunner::validationTests);
        run("coursework repository", TestRunner::courseworkRepositoryTests);
        run("module duplicate rules", TestRunner::moduleTests);
        run("undo and redo", TestRunner::undoTests);
        run("CSV utilities", TestRunner::csvUtilityTests);
        run("persistence round trip", TestRunner::persistenceTests);
        run("corrupt file handling", TestRunner::corruptFileTests);
        run("first-run seed data", TestRunner::seedTests);
        run("dashboard figures", TestRunner::dashboardTests);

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
        ModuleRepository modules = new ModuleRepository();
        CourseworkRepository courseworks = new CourseworkRepository();
        StudyTaskRepository tasks = new StudyTaskRepository();
        ValidationService validation = new ValidationService();

        AppContext context = new AppContext(new PersistenceService(tempDir().resolve("m.csv")));
        ModuleController controller = new ModuleController(modules, courseworks, tasks,
                context.getUndoManager(), validation, context.getPersistenceService());

        controller.add("CS5003NI", "Data Structures", "20");
        check("module added", modules.size() == 1, modules.size());

        expectValidation("duplicate module code rejected",
                () -> controller.add("cs5003ni", "Another name", "20"),
                "already exists");

        controller.add("CS5001NI", "Networks", "20");
        check("second module added", modules.size() == 2, modules.size());

        courseworks.add(new Coursework("cw1", "Report", "d", "CS5003NI",
                LocalDate.now().plusDays(7), 4, com.campusflow.model.Priority.HIGH,
                Status.NOT_STARTED, LocalDateTime.now()));

        controller.delete("CS5003NI");
        check("module in use is not deleted", modules.size() == 2, modules.size());
    }

    private static void undoTests() throws Exception {
        AppContext context = new AppContext(new PersistenceService(tempDir().resolve("u.csv")));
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
                com.campusflow.model.Priority.HIGH, Status.IN_PROGRESS, LocalDateTime.now());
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
        check("hours reloaded", loaded.getEstimatedHours() == 12.5, loaded.getEstimatedHours());
        check("status reloaded", loaded.getStatus() == Status.IN_PROGRESS, loaded.getStatus());
        check("due date reloaded",
                LocalDate.of(2030, 1, 10).equals(loaded.getDueDate()), loaded.getDueDate());
    }

    private static void corruptFileTests() throws Exception {
        Path file = tempDir().resolve("bad.csv");
        Files.write(file, ("# CampusFlow data v1\n"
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
                LocalDate.now().minusDays(3), 5, com.campusflow.model.Priority.HIGH,
                Status.NOT_STARTED, LocalDateTime.now()));
        repository.add(new Coursework("b", "Done one", "", "CS5003NI",
                LocalDate.now().plusDays(2), 3, com.campusflow.model.Priority.LOW,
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

    // -------------------------------------------------------------- utilities

    private static Coursework sample(String title) {
        return new Coursework(title.toLowerCase().replace(' ', '-'), title, "", "CS5003NI",
                LocalDate.now().plusDays(5), 3, com.campusflow.model.Priority.MEDIUM,
                Status.NOT_STARTED, LocalDateTime.now());
    }

    private static Path tempDir() {
        try {
            return Files.createTempDirectory("campusflow-test");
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
