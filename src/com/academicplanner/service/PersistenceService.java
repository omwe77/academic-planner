package com.academicplanner.service;

import com.academicplanner.model.Coursework;
import com.academicplanner.model.ExamSchedule;
import com.academicplanner.model.Module;
import com.academicplanner.model.StudyTask;
import com.academicplanner.model.TeachingSchedule;
import com.academicplanner.repository.CourseworkProgressRepository;
import com.academicplanner.repository.CourseworkRepository;
import com.academicplanner.repository.ExamScheduleRepository;
import com.academicplanner.repository.ModuleRepository;
import com.academicplanner.repository.StudyTaskRepository;
import com.academicplanner.repository.TeachingScheduleRepository;
import com.academicplanner.repository.UserRepository;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

// Loads and saves app data to ~/.academicplanner/data.csv (outside the repo).
public class PersistenceService {

    public enum MigrationStatus {
        NONE,
        MIGRATED,
        CONFLICT_BOTH_EXIST,
        LEGACY_CORRUPT
    }

    public static final class MigrationResult {
        public final MigrationStatus status;
        public final Path legacyFile;
        public final Path targetFile;
        public final String message;

        public MigrationResult(MigrationStatus status, Path legacyFile, Path targetFile, String message) {
            this.status = status;
            this.legacyFile = legacyFile;
            this.targetFile = targetFile;
            this.message = message;
        }
    }

    private static final DateTimeFormatter BACKUP_TS = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private final CsvStore store;
    private boolean loadFailed;

    public PersistenceService() {
        this(defaultDataFile());
    }

    /** Used by tests to point the store at a temporary directory. */
    public PersistenceService(Path dataFile) {
        this.store = new CsvStore(dataFile);
    }

    public static Path defaultDataDirectory() {
        return Paths.get(System.getProperty("user.home"), ".academicplanner");
    }

    public static Path defaultDataFile() {
        return defaultDataDirectory().resolve("data.csv");
    }

    public static Path defaultLegacyDataFile() {
        return Paths.get(System.getProperty("user.home"), ".campusflow", "data.csv");
    }

    public Path getDataFile() {
        return store.getDataFile();
    }

    public boolean isLoadFailed() {
        return loadFailed;
    }

    /**
     * Safely migrates a legacy data file to the new location without removing
     * the original or overwriting an existing new file.
     */
    public static MigrationResult migrateLegacyIfNeeded(Path legacyFile, Path newFile) {
        boolean legacyExists = legacyFile != null && Files.exists(legacyFile);
        boolean newExists = newFile != null && Files.exists(newFile);

        if (!legacyExists) {
            return new MigrationResult(MigrationStatus.NONE, legacyFile, newFile,
                    "No legacy data file found.");
        }
        if (newExists) {
            return new MigrationResult(MigrationStatus.CONFLICT_BOTH_EXIST, legacyFile, newFile,
                    "Both legacy (" + legacyFile + ") and current (" + newFile
                            + ") data files exist. Neither file was overwritten or merged.");
        }
        try {
            // Validate every supported record before copying
            new CsvStore(legacyFile).load();
            Path parent = newFile.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.copy(legacyFile, newFile, StandardCopyOption.COPY_ATTRIBUTES);
            // Re-verify copied target loads cleanly
            new CsvStore(newFile).load();
            return new MigrationResult(MigrationStatus.MIGRATED, legacyFile, newFile,
                    "Migrated legacy data from " + legacyFile + " to " + newFile
                            + ". Original file preserved.");
        } catch (IOException ex) {
            return new MigrationResult(MigrationStatus.LEGACY_CORRUPT, legacyFile, newFile,
                    "Legacy data file could not be migrated because it is unreadable or corrupt: "
                            + ex.getMessage());
        }
    }

    /**
     * Creates a timestamped recovery copy of a corrupt data file without
     * modifying or overwriting the original.
     */
    public static Path backupCorruptFile(Path file) throws IOException {
        if (file == null || !Files.exists(file)) {
            return null;
        }
        String name = file.getFileName().toString() + ".corrupt-" + LocalDateTime.now().format(BACKUP_TS) + ".bak";
        Path backup = file.resolveSibling(name);
        Files.copy(file, backup, StandardCopyOption.COPY_ATTRIBUTES);
        return backup;
    }

    /**
     * Loads saved records into the repositories, seeding a first-run data set when
     * no file exists.
     *
     * @throws IOException when the file exists but cannot be read
     */
    public void loadInto(ModuleRepository modules,
                         CourseworkRepository courseworks,
                         StudyTaskRepository tasks) throws IOException {
        loadInto(modules, courseworks, tasks, null, null, null, null);
    }

    /**
     * Loads saved records into all repositories, seeding a first-run data set
     * when no file exists.
     */
    public void loadInto(ModuleRepository modules,
                         CourseworkRepository courseworks,
                         StudyTaskRepository tasks,
                         UserRepository users,
                         TeachingScheduleRepository schedules,
                         ExamScheduleRepository exams,
                         CourseworkProgressRepository progress) throws IOException {
        if (!store.exists()) {
            seed(modules, courseworks, tasks, schedules, exams);
            loadFailed = false;
            return;
        }
        CsvStore.Snapshot snapshot;
        try {
            snapshot = store.load();
        } catch (IOException ex) {
            loadFailed = true;
            throw ex;
        }
        loadFailed = false;
        modules.replaceAll(snapshot.getModules());
        courseworks.replaceAll(snapshot.getCourseworks());
        tasks.replaceAll(snapshot.getTasks());
        if (users != null) {
            users.replaceAll(snapshot.getUsers());
        }
        if (schedules != null) {
            schedules.replaceAll(snapshot.getSchedules());
        }
        if (exams != null) {
            exams.replaceAll(snapshot.getExams());
        }
        if (progress != null) {
            progress.replaceAll(snapshot.getProgressList());
        }
    }

    /**
     * Writes the current state to disk.
     *
     * @throws IOException when the file cannot be written
     */
    public void save(ModuleRepository modules,
                     CourseworkRepository courseworks,
                     StudyTaskRepository tasks) throws IOException {
        requireWritable();
        store.save(modules.getAll(), courseworks.getAll(), tasks.getAll());
    }

    public void save(ModuleRepository modules,
                     CourseworkRepository courseworks,
                     StudyTaskRepository tasks,
                     UserRepository users,
                     TeachingScheduleRepository schedules,
                     ExamScheduleRepository exams,
                     CourseworkProgressRepository progress) throws IOException {
        requireWritable();
        store.save(modules.getAll(), courseworks.getAll(), tasks.getAll(),
                users.getAll(), schedules.getAll(), exams.getAll(), progress.getAll());
    }

    private void requireWritable() throws IOException {
        if (loadFailed) {
            throw new IOException("Saving is blocked because the existing data file "
                    + store.getDataFile() + " failed to load. Recover or move the file first.");
        }
    }

    /** Builds the first-run data set, including modules, schedules, exams, and study tasks. */
    private void seed(ModuleRepository modules,
                      CourseworkRepository courseworks,
                      StudyTaskRepository tasks,
                      TeachingScheduleRepository schedules,
                      ExamScheduleRepository exams) {
        modules.add(new Module("CS5001NI", "Computer Networks", 20));
        modules.add(new Module("CS5002NI", "Database Systems", 20));
        modules.add(new Module("CS5003NI", "Data Structures and Specialist Programming", 20));
        modules.add(new Module("CS5004NI", "Software Engineering", 20));

        java.util.List<Coursework> seeded = SeedData.coursework();
        for (Coursework coursework : seeded) {
            courseworks.add(coursework);
        }

        if (schedules != null) {
            for (TeachingSchedule s : SeedData.schedules()) {
                schedules.add(s);
            }
        }
        if (exams != null) {
            for (ExamSchedule e : SeedData.exams()) {
                exams.add(e);
            }
        }

        // A small checklist so the Study Tasks screen is not empty on first run.
        Coursework first = seeded.get(0);
        tasks.add(new StudyTask(com.academicplanner.util.IdGenerator.nextId(),
                first.getId(), "Draft the introduction", true));
        tasks.add(new StudyTask(com.academicplanner.util.IdGenerator.nextId(),
                first.getId(), "Collect evidence screenshots", false));
        tasks.add(new StudyTask(com.academicplanner.util.IdGenerator.nextId(),
                first.getId(), "Proof-read section 6", false));
    }
}
