package com.campusflow.controller;

import com.campusflow.repository.CourseworkProgressRepository;
import com.campusflow.repository.CourseworkRepository;
import com.campusflow.repository.ExamScheduleRepository;
import com.campusflow.repository.ModuleRepository;
import com.campusflow.repository.StudyTaskRepository;
import com.campusflow.repository.TeachingScheduleRepository;
import com.campusflow.repository.UndoManager;
import com.campusflow.repository.UserRepository;
import com.campusflow.service.AuthService;
import com.campusflow.service.PersistenceService;
import com.campusflow.service.ValidationService;

import java.io.IOException;

/**
 * Composition root for the model, repository, service, and controller layers.
 */
public final class AppContext {

    private final ModuleRepository moduleRepository = new ModuleRepository();
    private final CourseworkRepository courseworkRepository = new CourseworkRepository();
    private final StudyTaskRepository studyTaskRepository = new StudyTaskRepository();
    private final UserRepository userRepository = new UserRepository();
    private final TeachingScheduleRepository teachingScheduleRepository = new TeachingScheduleRepository();
    private final ExamScheduleRepository examScheduleRepository = new ExamScheduleRepository();
    private final CourseworkProgressRepository progressRepository = new CourseworkProgressRepository();
    private final UndoManager undoManager = new UndoManager();
    private final SessionContext sessionContext = new SessionContext();

    private final ValidationService validationService = new ValidationService();
    private final PersistenceService persistenceService;
    private final AuthService authService;

    private final ModuleController moduleController;
    private final CourseworkController courseworkController;
    private final StudyTaskController studyTaskController;
    private final DashboardController dashboardController;
    private final TeachingScheduleController teachingScheduleController;
    private final ExamScheduleController examScheduleController;

    public AppContext() {
        this(new PersistenceService());
    }

    /** Used by tests to inject a store pointed at a temporary directory. */
    public AppContext(PersistenceService persistenceService) {
        this.persistenceService = persistenceService;
        this.authService = new AuthService(userRepository, sessionContext);

        this.moduleController = new ModuleController(moduleRepository, courseworkRepository,
                studyTaskRepository, teachingScheduleRepository, examScheduleRepository,
                undoManager, validationService, persistenceService, sessionContext, this::saveAll);
        this.courseworkController = new CourseworkController(courseworkRepository, moduleRepository,
                studyTaskRepository, progressRepository, undoManager, validationService,
                persistenceService, sessionContext, this::saveAll);
        this.studyTaskController = new StudyTaskController(studyTaskRepository, courseworkRepository,
                moduleRepository, undoManager, validationService, persistenceService,
                sessionContext, this::saveAll);
        this.dashboardController = new DashboardController(courseworkRepository,
                progressRepository, examScheduleRepository, moduleRepository,
                teachingScheduleRepository, studyTaskRepository, sessionContext);
        this.teachingScheduleController = new TeachingScheduleController(
                teachingScheduleRepository, moduleRepository, sessionContext, this::saveAll);
        this.examScheduleController = new ExamScheduleController(
                examScheduleRepository, moduleRepository, sessionContext, this::saveAll);
    }

    public void loadAll() throws IOException {
        persistenceService.loadInto(moduleRepository, courseworkRepository, studyTaskRepository,
                userRepository, teachingScheduleRepository, examScheduleRepository, progressRepository);
    }

    public void saveAll() {
        try {
            persistenceService.save(moduleRepository, courseworkRepository, studyTaskRepository,
                    userRepository, teachingScheduleRepository, examScheduleRepository, progressRepository);
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }

    public ModuleRepository getModuleRepository() {
        return moduleRepository;
    }

    public CourseworkRepository getCourseworkRepository() {
        return courseworkRepository;
    }

    public StudyTaskRepository getStudyTaskRepository() {
        return studyTaskRepository;
    }

    public UserRepository getUserRepository() {
        return userRepository;
    }

    public TeachingScheduleRepository getTeachingScheduleRepository() {
        return teachingScheduleRepository;
    }

    public ExamScheduleRepository getExamScheduleRepository() {
        return examScheduleRepository;
    }

    public CourseworkProgressRepository getProgressRepository() {
        return progressRepository;
    }

    public UndoManager getUndoManager() {
        return undoManager;
    }

    public SessionContext getSessionContext() {
        return sessionContext;
    }

    public AuthService getAuthService() {
        return authService;
    }

    public PersistenceService getPersistenceService() {
        return persistenceService;
    }

    public ModuleController getModuleController() {
        return moduleController;
    }

    public CourseworkController getCourseworkController() {
        return courseworkController;
    }

    public StudyTaskController getStudyTaskController() {
        return studyTaskController;
    }

    public DashboardController getDashboardController() {
        return dashboardController;
    }

    public TeachingScheduleController getTeachingScheduleController() {
        return teachingScheduleController;
    }

    public ExamScheduleController getExamScheduleController() {
        return examScheduleController;
    }

    /** Registers the same listener on every controller. */
    public void setListener(AppListener listener) {
        moduleController.setListener(listener);
        courseworkController.setListener(listener);
        studyTaskController.setListener(listener);
        teachingScheduleController.setListener(listener);
        examScheduleController.setListener(listener);
    }
}
