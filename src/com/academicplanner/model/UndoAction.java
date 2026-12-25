package com.academicplanner.model;

/**
 * One reversible user operation.
 *
 * <p>{@link com.academicplanner.repository.UndoManager} keeps these on a
 * {@link java.util.Stack}, which gives last-in-first-out undo semantics.</p>
 */
public final class UndoAction {

    private final String description;
    private final Runnable undo;
    private final Runnable redo;

    public UndoAction(String description, Runnable undo, Runnable redo) {
        this.description = description;
        this.undo = undo;
        this.redo = redo;
    }

    public String getDescription() {
        return description;
    }

    public void undo() {
        undo.run();
    }

    public void redo() {
        redo.run();
    }

    @Override
    public String toString() {
        return description;
    }
}
