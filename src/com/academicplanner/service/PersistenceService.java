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
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Coordinates loading and saving between the repositories and the CSV file.
 *
 * <p>Data always lives in {@code <user home>/.academicplanner/data.csv}, never next to
 * the jar and never inside the repository, so publishing the project cannot leak
 * a student's records.</p>
 */
public class PersistenceService {

    private final CsvStore store;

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

    public Path getDataFile() {
        return store.getDataFile();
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
            return;
        }
        CsvStore.Snapshot snapshot = store.load();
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
        store.save(modules.getAll(), courseworks.getAll(), tasks.getAll());
    }

    public void save(ModuleRepository modules,
                     CourseworkRepository courseworks,
                     StudyTaskRepository tasks,
                     UserRepository users,
                     TeachingScheduleRepository schedules,
                     ExamScheduleRepository exams,
                     CourseworkProgressRepository progress) throws IOException {
        store.save(modules.getAll(), courseworks.getAll(), tasks.getAll(),
                users.getAll(), schedules.getAll(), exams.getAll(), progress.getAll());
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
