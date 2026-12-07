package com.campusflow.service;

import com.campusflow.model.Coursework;
import com.campusflow.model.Module;
import com.campusflow.model.StudyTask;
import com.campusflow.repository.CourseworkRepository;
import com.campusflow.repository.ModuleRepository;
import com.campusflow.repository.StudyTaskRepository;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Coordinates loading and saving between the repositories and the CSV file.
 *
 * <p>Data always lives in {@code <user home>/.campusflow/data.csv}, never next to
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
        return Paths.get(System.getProperty("user.home"), ".campusflow");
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
        if (!store.exists()) {
            seed(modules, courseworks, tasks);
            return;
        }
        CsvStore.Snapshot snapshot = store.load();
        modules.replaceAll(snapshot.getModules());
        courseworks.replaceAll(snapshot.getCourseworks());
        tasks.replaceAll(snapshot.getTasks());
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

    /** Builds the first-run data set, including modules and a few study tasks. */
    private void seed(ModuleRepository modules,
                      CourseworkRepository courseworks,
                      StudyTaskRepository tasks) {
        modules.add(new Module("CS5001NI", "Computer Networks", 20));
        modules.add(new Module("CS5002NI", "Database Systems", 20));
        modules.add(new Module("CS5003NI", "Data Structures and Specialist Programming", 20));
        modules.add(new Module("CS5004NI", "Software Engineering", 20));

        java.util.List<Coursework> seeded = SeedData.coursework();
        for (Coursework coursework : seeded) {
            courseworks.add(coursework);
        }

        // A small checklist so the Study Tasks screen is not empty on first run.
        Coursework first = seeded.get(0);
        tasks.add(new StudyTask(com.campusflow.util.IdGenerator.nextId(),
                first.getId(), "Draft the introduction", true));
        tasks.add(new StudyTask(com.campusflow.util.IdGenerator.nextId(),
                first.getId(), "Collect evidence screenshots", false));
        tasks.add(new StudyTask(com.campusflow.util.IdGenerator.nextId(),
                first.getId(), "Proof-read section 6", false));
    }
}
