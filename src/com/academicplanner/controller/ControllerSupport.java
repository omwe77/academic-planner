package com.academicplanner.controller;

import java.io.IOException;

/**
 * Shared persistence helper so every controller commits or rolls back
 * in-memory mutations consistently and keeps the UI in sync.
 */
final class ControllerSupport {

    private ControllerSupport() {
    }

    static boolean persistAndNotify(Runnable saveAll,
                                    Runnable rollback,
                                    AppListener listener,
                                    String successMessage) {
        return persistAndNotify(saveAll, rollback, null, listener, successMessage);
    }

    static boolean persistAndNotify(Runnable saveAll,
                                    Runnable rollback,
                                    Runnable afterSave,
                                    AppListener listener,
                                    String successMessage) {
        try {
            saveAll.run();
        } catch (RuntimeException ex) {
            if (rollback != null) {
                rollback.run();
            }
            Throwable cause = ex.getCause() instanceof IOException ? ex.getCause() : ex;
            String detail = cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
            if (listener != null) {
                listener.dataChanged("Save failed; changes were reverted.");
                listener.error("Changes could not be saved to disk and were reverted: " + detail);
            }
            return false;
        }
        if (afterSave != null) {
            afterSave.run();
        }
        if (listener != null) {
            listener.dataChanged(successMessage);
        }
        return true;
    }
}
