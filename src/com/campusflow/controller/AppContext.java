package com.campusflow.controller;

import com.campusflow.repository.CourseworkRepository;
import com.campusflow.repository.ModuleRepository;
import com.campusflow.repository.StudyTaskRepository;
import com.campusflow.repository.UndoManager;
import com.campusflow.service.PersistenceService;
import com.campusflow.service.ValidationService;

/**
 * Composition root for the model and controller layers.
 *
 * <p>Constructing everything in one place keeps the view free of wiring logic and
 * makes the dependency direction obvious: view to controller to repository/service.</p>
 */
public final class AppContext {

    private final ModuleRepository moduleRepository = new ModuleRepository();
    private final CourseworkRepository courseworkRepository = new CourseworkRepository();
    private final StudyTaskRepository studyTaskRepository = new StudyTaskRepository();
    private final UndoManager undoManager = new UndoManager();

    private final ValidationService validationService = new ValidationService();
    private final PersistenceService persistenceService;

    private final ModuleController moduleController;
    private final CourseworkController courseworkController;
    private final StudyTaskController studyTaskController;
    private final DashboardController dashboardController;

    public AppContext() {
        this(new PersistenceService());
    }

    /** Used by tests to inject a store pointed at a temporary directory. */
    public AppContext(PersistenceService persistenceService) {
        this.persistenceService = persistenceService;

        this.moduleController = new ModuleController(moduleRepository, courseworkRepository,
                studyTaskRepository, undoManager, validationService, persistenceService);
        this.courseworkController = new CourseworkController(courseworkRepository, moduleRepository,
                studyTaskRepository, undoManager, validationService, persistenceService);
        this.studyTaskController = new StudyTaskController(studyTaskRepository, courseworkRepository,
                moduleRepository, undoManager, validationService, persistenceService);
        this.dashboardController = new DashboardController(courseworkRepository);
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

    public UndoManager getUndoManager() {
        return undoManager;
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

    /** Registers the same listener on every controller. */
    public void setListener(AppListener listener) {
        moduleController.setListener(listener);
        courseworkController.setListener(listener);
        studyTaskController.setListener(listener);
    }
}
