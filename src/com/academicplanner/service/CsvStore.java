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
import java.nio.file.AccessDeniedException;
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

// Reads and writes ~/.academicplanner/data.csv using prefixed record lines and atomic temp-file saves.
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
     * @return the loaded record snapshot
     * @throws IOException when the file cannot be read or contains a corrupt
     * line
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
                } catch (IllegalArgumentException | DateTimeParseException | IndexOutOfBoundsException ex) {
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
     * Writes every collection, replacing the previous file atomically where
     * supported.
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
        Throwable primaryFailure = null;
        try {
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

            moveReplacing(temp, dataFile);
        } catch (IOException | RuntimeException | Error ex) {
            primaryFailure = ex;
            throw ex;
        } finally {
            try {
                Files.deleteIfExists(temp);
            } catch (IOException cleanupEx) {
                if (primaryFailure != null) {
                    primaryFailure.addSuppressed(cleanupEx);
                } else {
                    throw cleanupEx;
                }
            }
        }
    }

    private static void moveReplacing(Path temp, Path target) throws IOException {
        for (int attempt = 0; attempt < 3; attempt++) {
            try {
                try {
                    Files.move(temp, target,
                            StandardCopyOption.REPLACE_EXISTING,
                            StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException ex) {
                    // Some filesystems (notably OneDrive reparse points) reject ATOMIC_MOVE.
                    Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
                }
                return;
            } catch (AccessDeniedException ex) {
                if (attempt == 2) {
                    throw ex;
                }
                try {
                    Thread.sleep(25);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw ex;
                }
            }
        }
    }

    private void requireFieldCount(String kind, List<String> fields, int expected) {
        if (fields.size() != expected) {
            throw new IllegalArgumentException(kind + " record expected " + expected
                    + " fields but found " + fields.size());
        }
    }

    private void requireNonBlank(String label, String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(label + " must not be empty");
        }
    }

    private void parseLine(String line, Snapshot snapshot) {
        List<String> f = CsvUtils.split(line);
        if (f.isEmpty()) {
            throw new IllegalArgumentException("empty record line");
        }
        String kind = f.get(0);
        switch (kind) {
            case KIND_MODULE:
                requireFieldCount(KIND_MODULE, f, 4);
                requireNonBlank("module code", f.get(1));
                requireNonBlank("module name", f.get(2));
                int credits = Integer.parseInt(f.get(3).trim());
                if (credits < 0) {
                    throw new IllegalArgumentException("module credits cannot be negative");
                }
                snapshot.modules.add(new Module(f.get(1), f.get(2), credits));
                break;
            case KIND_COURSEWORK:
                requireFieldCount(KIND_COURSEWORK, f, 10);
                requireNonBlank("coursework id", f.get(1));
                requireNonBlank("coursework title", f.get(2));
                requireNonBlank("module code", f.get(4));
                double hours = Double.parseDouble(f.get(6).trim());
                if (hours < 0 || Double.isNaN(hours) || Double.isInfinite(hours)) {
                    throw new IllegalArgumentException("estimated hours must be a non-negative finite number");
                }
                snapshot.courseworks.add(new Coursework(
                        f.get(1),
                        f.get(2),
                        f.get(3),
                        f.get(4),
                        LocalDate.parse(f.get(5).trim(), DateUtils.DISPLAY_FORMAT),
                        hours,
                        Priority.fromString(f.get(7)),
                        Status.fromString(f.get(8)),
                        f.get(9).trim().isEmpty() ? LocalDateTime.now() : LocalDateTime.parse(f.get(9).trim(), TIMESTAMP_FORMAT)));
                break;
            case KIND_TASK:
                if (f.size() != 5 && f.size() != 6) {
                    throw new IllegalArgumentException(KIND_TASK + " record expected 5 (legacy) or 6 fields but found " + f.size());
                }
                String taskId = f.get(1);
                requireNonBlank("task id", taskId);
                requireNonBlank("coursework id", f.get(2));
                for (StudyTask stored : snapshot.tasks) {
                    if (stored.getId().equals(taskId)) {
                        throw new IllegalArgumentException("duplicate task id \"" + taskId + "\"");
                    }
                }
                if (f.size() == 6) {
                    requireNonBlank("task student id", f.get(3));
                    snapshot.tasks.add(new StudyTask(taskId, f.get(2), f.get(3), f.get(4), parseBooleanStrict("task completion", f.get(5))));
                } else {
                    // Legacy v1 format: TASK,id,courseworkId,title,done
                    snapshot.tasks.add(new StudyTask(taskId, f.get(2), f.get(3), parseBooleanStrict("task completion", f.get(4))));
                }
                break;
            case KIND_USER:
                requireFieldCount(KIND_USER, f, 8);
                requireNonBlank("user id", f.get(1));
                requireNonBlank("username", f.get(2));
                requireNonBlank("password hash", f.get(4));
                requireNonBlank("salt", f.get(5));
                if (!AuthService.isValidEncodedCredential(f.get(4), AuthService.HASH_BYTES)) {
                    throw new IllegalArgumentException("invalid Base64 password hash or length");
                }
                if (!AuthService.isValidEncodedCredential(f.get(5), AuthService.SALT_BYTES)) {
                    throw new IllegalArgumentException("invalid Base64 salt or length");
                }
                snapshot.users.add(new User(
                        f.get(1), f.get(2), f.get(3), f.get(4), f.get(5),
                        Role.valueOf(f.get(6).trim().toUpperCase()),
                        parseBooleanStrict("user active", f.get(7))));
                break;
            case KIND_SCHEDULE:
                requireFieldCount(KIND_SCHEDULE, f, 9);
                requireNonBlank("schedule id", f.get(1));
                requireNonBlank("module code", f.get(2));
                snapshot.schedules.add(new TeachingSchedule(
                        f.get(1), f.get(2), f.get(3),
                        DayOfWeek.valueOf(f.get(4).trim().toUpperCase()),
                        LocalTime.parse(f.get(5).trim()),
                        LocalTime.parse(f.get(6).trim()),
                        f.get(7), f.get(8)));
                break;
            case KIND_EXAM:
                requireFieldCount(KIND_EXAM, f, 9);
                requireNonBlank("exam id", f.get(1));
                requireNonBlank("module code", f.get(2));
                snapshot.exams.add(new ExamSchedule(
                        f.get(1), f.get(2), f.get(3),
                        LocalDate.parse(f.get(4).trim(), DateUtils.DISPLAY_FORMAT),
                        LocalTime.parse(f.get(5).trim()),
                        LocalTime.parse(f.get(6).trim()),
                        f.get(7), f.get(8)));
                break;
            case KIND_PROGRESS:
                requireFieldCount(KIND_PROGRESS, f, 5);
                requireNonBlank("coursework id", f.get(1));
                requireNonBlank("student id", f.get(2));
                snapshot.progressList.add(new CourseworkProgress(
                        f.get(1), f.get(2),
                        Status.fromString(f.get(3)),
                        f.get(4).trim().isEmpty() ? LocalDateTime.now() : LocalDateTime.parse(f.get(4).trim(), TIMESTAMP_FORMAT)));
                break;
            default:
                throw new IllegalArgumentException("unknown record type \"" + kind + "\"");
        }
    }

    private boolean parseBooleanStrict(String fieldLabel, String text) {
        if ("true".equalsIgnoreCase(text.trim())) {
            return true;
        }
        if ("false".equalsIgnoreCase(text.trim())) {
            return false;
        }
        throw new IllegalArgumentException(
                "invalid " + fieldLabel + " value \"" + text + "\"; expected true or false");
    }

    /**
     * Everything read from disk in one object.
     */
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
