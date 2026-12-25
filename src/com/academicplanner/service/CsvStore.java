package com.academicplanner.service;

import com.academicplanner.model.Coursework;
import com.academicplanner.model.CourseworkProgress;
import com.academicplanner.model.ExamSchedule;
import com.academicplanner.model.Module;
import com.academicplanner.model.Priority;
import com.academicplanner.model.Role;
import com.academicplanner.model.Status;
import com.academicplanner.model.StudyTask;
import com.academicplanner.model.TeachingSchedule;
import com.academicplanner.model.User;
import com.academicplanner.util.CsvUtils;
import com.academicplanner.util.DateUtils;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Reads and writes the single CSV data file.
 *
 * <p>Storage design:</p>
 * <ul>
 *   <li>one file, owned by the user profile directory, never inside the repository;</li>
 *   <li>each line is prefixed with a record type so all three record kinds can share
 *       one file without a fragile section marker;</li>
 *   <li>saving writes a temporary file and then moves it into place, so a crash
 *       cannot leave a half-written data file.</li>
 * </ul>
 *
 * <p>Every I/O failure is reported as {@link IOException}, which the requirement
 * asks to be handled explicitly at the top level.</p>
 */
public class CsvStore {

    private static final DateTimeFormatter TIMESTAMP_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final String HEADER = "# Academic Planner data v2";
    private static final String KIND_MODULE = "MODULE";
    private static final String KIND_COURSEWORK = "COURSEWORK";
    private static final String KIND_TASK = "TASK";
    private static final String KIND_USER = "USER";
    private static final String KIND_SCHEDULE = "SCHEDULE";
    private static final String KIND_EXAM = "EXAM";
    private static final String KIND_PROGRESS = "PROGRESS";

    private final Path dataFile;

    public CsvStore(Path dataFile) {
        this.dataFile = dataFile;
    }

    public Path getDataFile() {
        return dataFile;
    }

    public boolean exists() {
        return Files.exists(dataFile);
    }

    /**
     * Loads everything from disk.
     *
     * @return the three record collections
     * @throws IOException when the file cannot be read or contains a corrupt line
     */
    public Snapshot load() throws IOException {
        Snapshot snapshot = new Snapshot();
        if (!Files.exists(dataFile)) {
            return snapshot;
        }

        try (BufferedReader reader = Files.newBufferedReader(dataFile, StandardCharsets.UTF_8)) {
            String line;
            int lineNumber = 0;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                    continue;
                }
                try {
                    parseLine(trimmed, snapshot);
                } catch (IllegalArgumentException | DateTimeParseException | ArrayIndexOutOfBoundsException ex) {
                    // Explicit handling keeps a corrupt file from crashing the
                    // application; the line number makes it fixable.
                    throw new IOException("Data file " + dataFile + " is corrupt at line "
                            + lineNumber + ": " + ex.getMessage(), ex);
                }
            }
        }
        return snapshot;
    }

    public void save(List<Module> modules,
                     List<Coursework> courseworks,
                     List<StudyTask> tasks) throws IOException {
        save(modules, courseworks, tasks,
                Collections.emptyList(), Collections.emptyList(),
                Collections.emptyList(), Collections.emptyList());
    }

    /**
     * Writes every collection, replacing the previous file atomically.
     *
     * @throws IOException when the file cannot be written
     */
    public void save(List<Module> modules,
                     List<Coursework> courseworks,
                     List<StudyTask> tasks,
                     List<User> users,
                     List<TeachingSchedule> schedules,
                     List<ExamSchedule> exams,
                     List<CourseworkProgress> progressList) throws IOException {
        Path parent = dataFile.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        Path temp = dataFile.resolveSibling(dataFile.getFileName() + ".tmp");
        try (BufferedWriter writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
            writer.write(HEADER);
            writer.newLine();

            for (User u : users) {
                writer.write(CsvUtils.join(KIND_USER,
                        u.getId(),
                        u.getUsername(),
                        u.getDisplayName(),
                        u.getPasswordHash(),
                        u.getSalt(),
                        u.getRole().name(),
                        String.valueOf(u.isActive())));
                writer.newLine();
            }
            for (Module module : modules) {
                writer.write(CsvUtils.join(KIND_MODULE,
                        module.getCode(),
                        module.getName(),
                        String.valueOf(module.getCredits())));
                writer.newLine();
            }
            for (Coursework c : courseworks) {
                writer.write(CsvUtils.join(KIND_COURSEWORK,
                        c.getId(),
                        c.getTitle(),
                        c.getDescription(),
                        c.getModuleCode(),
                        DateUtils.format(c.getDueDate()),
                        String.valueOf(c.getEstimatedHours()),
                        c.getPriority().name(),
                        c.getStatus().name(),
                        c.getCreatedAt() == null ? "" : c.getCreatedAt().format(TIMESTAMP_FORMAT)));
                writer.newLine();
            }
            for (StudyTask task : tasks) {
                writer.write(CsvUtils.join(KIND_TASK,
                        task.getId(),
                        task.getCourseworkId(),
                        task.getStudentId(),
                        task.getTitle(),
                        String.valueOf(task.isDone())));
                writer.newLine();
            }
            for (TeachingSchedule s : schedules) {
                writer.write(CsvUtils.join(KIND_SCHEDULE,
                        s.getId(),
                        s.getModuleCode(),
                        s.getClassName(),
                        s.getDayOfWeek().name(),
                        s.getStartTime().toString(),
                        s.getEndTime().toString(),
                        s.getRoom(),
                        s.getTeacherName()));
                writer.newLine();
            }
            for (ExamSchedule e : exams) {
                writer.write(CsvUtils.join(KIND_EXAM,
                        e.getId(),
                        e.getModuleCode(),
                        e.getClassName(),
                        DateUtils.format(e.getExamDate()),
                        e.getStartTime().toString(),
                        e.getEndTime().toString(),
                        e.getVenue(),
                        e.getInstructions()));
                writer.newLine();
            }
            for (CourseworkProgress p : progressList) {
                writer.write(CsvUtils.join(KIND_PROGRESS,
                        p.getCourseworkId(),
                        p.getStudentId(),
                        p.getStatus().name(),
                        p.getUpdatedAt() == null ? "" : p.getUpdatedAt().format(TIMESTAMP_FORMAT)));
                writer.newLine();
            }
        }

        try {
            Files.move(temp, dataFile,
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException ex) {
            // Some file systems (notably across OneDrive reparse points) cannot do an
            // atomic move; a plain replace is the documented fallback.
            Files.move(temp, dataFile, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private void parseLine(String line, Snapshot snapshot) {
        List<String> f = CsvUtils.split(line);
        String kind = f.get(0);
        switch (kind) {
            case KIND_MODULE:
                snapshot.modules.add(new Module(f.get(1), f.get(2), Integer.parseInt(f.get(3))));
                break;
            case KIND_COURSEWORK:
                snapshot.courseworks.add(new Coursework(
                        f.get(1),
                        f.get(2),
                        f.get(3),
                        f.get(4),
                        LocalDate.parse(f.get(5), DateUtils.DISPLAY_FORMAT),
                        Double.parseDouble(f.get(6)),
                        Priority.fromString(f.get(7)),
                        Status.fromString(f.get(8)),
                        f.get(9).isEmpty() ? LocalDateTime.now() : LocalDateTime.parse(f.get(9), TIMESTAMP_FORMAT)));
                break;
            case KIND_TASK:
                String taskId = f.get(1);
                for (StudyTask stored : snapshot.tasks) {
                    if (stored.getId().equals(taskId)) {
                        throw new IllegalArgumentException("duplicate task id \"" + taskId + "\"");
                    }
                }
                if (f.size() >= 6) {
                    snapshot.tasks.add(new StudyTask(taskId, f.get(2), f.get(3), f.get(4), parseCompletion(f.get(5))));
                } else {
                    snapshot.tasks.add(new StudyTask(taskId, f.get(2), f.get(3), parseCompletion(f.get(4))));
                }
                break;
            case KIND_USER:
                snapshot.users.add(new User(
                        f.get(1), f.get(2), f.get(3), f.get(4), f.get(5),
                        Role.valueOf(f.get(6).trim().toUpperCase()),
                        Boolean.parseBoolean(f.get(7))));
                break;
            case KIND_SCHEDULE:
                snapshot.schedules.add(new TeachingSchedule(
                        f.get(1), f.get(2), f.get(3),
                        DayOfWeek.valueOf(f.get(4).trim().toUpperCase()),
                        LocalTime.parse(f.get(5)),
                        LocalTime.parse(f.get(6)),
                        f.get(7), f.get(8)));
                break;
            case KIND_EXAM:
                snapshot.exams.add(new ExamSchedule(
                        f.get(1), f.get(2), f.get(3),
                        LocalDate.parse(f.get(4), DateUtils.DISPLAY_FORMAT),
                        LocalTime.parse(f.get(5)),
                        LocalTime.parse(f.get(6)),
                        f.get(7), f.get(8)));
                break;
            case KIND_PROGRESS:
                snapshot.progressList.add(new CourseworkProgress(
                        f.get(1), f.get(2),
                        Status.fromString(f.get(3)),
                        f.get(4).isEmpty() ? LocalDateTime.now() : LocalDateTime.parse(f.get(4), TIMESTAMP_FORMAT)));
                break;
            default:
                // Unknown record kinds are ignored so a future version can add them
                // without breaking this one.
                break;
        }
    }

    /**
     * Accepts only true/false (any case). {@link Boolean#parseBoolean(String)} would
     * silently turn "yes" or "1" into false, hiding a corrupt record.
     */
    private boolean parseCompletion(String text) {
        if ("true".equalsIgnoreCase(text)) {
            return true;
        }
        if ("false".equalsIgnoreCase(text)) {
            return false;
        }
        throw new IllegalArgumentException(
                "invalid task completion value \"" + text + "\"; expected true or false");
    }

    /** Everything read from disk in one object. */
    public static final class Snapshot {
        private final List<Module> modules = new ArrayList<>();
        private final List<Coursework> courseworks = new ArrayList<>();
        private final List<StudyTask> tasks = new ArrayList<>();
        private final List<User> users = new ArrayList<>();
        private final List<TeachingSchedule> schedules = new ArrayList<>();
        private final List<ExamSchedule> exams = new ArrayList<>();
        private final List<CourseworkProgress> progressList = new ArrayList<>();

        public List<Module> getModules() {
            return modules;
        }

        public List<Coursework> getCourseworks() {
            return courseworks;
        }

        public List<StudyTask> getTasks() {
            return tasks;
        }

        public List<User> getUsers() {
            return users;
        }

        public List<TeachingSchedule> getSchedules() {
            return schedules;
        }

        public List<ExamSchedule> getExams() {
            return exams;
        }

        public List<CourseworkProgress> getProgressList() {
            return progressList;
        }
    }
}
