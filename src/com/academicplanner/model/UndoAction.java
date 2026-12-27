package com.academicplanner.model;

import java.util.function.BooleanSupplier;

/**
 * One reversible user operation.
 *
 * <p>{@link com.academicplanner.repository.UndoManager} keeps these on a
 * {@link java.util.Stack}, which gives last-in-first-out undo semantics.</p>
 */
public final class UndoAction {

    private final String description;
    private final BooleanSupplier undo;
    private final BooleanSupplier redo;

    public UndoAction(String description, Runnable undo, Runnable redo) {
        this(description,
                () -> {
                    undo.run();
                    return true;
                },
                () -> {
                    redo.run();
                    return true;
                });
    }

    public UndoAction(String description, BooleanSupplier undo, BooleanSupplier redo) {
        this.description = description;
        this.undo = undo;
        this.redo = redo;
    }

    public String getDescription() {
        return description;
    }

    /** Executes undo and returns {@code false} if persistence failed and was reverted. */
    public boolean executeUndo() {
        return undo.getAsBoolean();
    }

    /** Executes redo and returns {@code false} if persistence failed and was reverted. */
    public boolean executeRedo() {
        return redo.getAsBoolean();
    }

    public void undo() {
        executeUndo();
    }

    public void redo() {
        executeRedo();
    }

    @Override
    public String toString() {
        return description;
    }
}
