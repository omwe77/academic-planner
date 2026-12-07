package com.campusflow.repository;

import com.campusflow.model.UndoAction;

import java.util.Stack;

/**
 * Undo/redo history built on {@link Stack}, the assessed structure for LIFO undo.
 *
 * <p>Undoing pops from the undo stack and pushes onto the redo stack; performing a
 * new action clears the redo stack, as in any editor.</p>
 */
public class UndoManager {

    private final Stack<UndoAction> undoStack = new Stack<>();
    private final Stack<UndoAction> redoStack = new Stack<>();

    /** Records a new action and invalidates any pending redo. */
    public void push(UndoAction action) {
        if (action == null) {
            return;
        }
        undoStack.push(action);
        redoStack.clear();
    }

    public boolean canUndo() {
        return !undoStack.isEmpty();
    }

    public boolean canRedo() {
        return !redoStack.isEmpty();
    }

    /** Description of the next action to undo, or null. */
    public String peekUndoDescription() {
        return undoStack.isEmpty() ? null : undoStack.peek().getDescription();
    }

    /** Description of the next action to redo, or null. */
    public String peekRedoDescription() {
        return redoStack.isEmpty() ? null : redoStack.peek().getDescription();
    }

    /**
     * Reverses the most recent action.
     *
     * @return true when something was undone
     */
    public boolean undo() {
        if (undoStack.isEmpty()) {
            return false;
        }
        UndoAction action = undoStack.pop();
        action.undo();
        redoStack.push(action);
        return true;
    }

    /**
     * Re-applies the most recently undone action.
     *
     * @return true when something was redone
     */
    public boolean redo() {
        if (redoStack.isEmpty()) {
            return false;
        }
        UndoAction action = redoStack.pop();
        action.redo();
        undoStack.push(action);
        return true;
    }

    public int undoDepth() {
        return undoStack.size();
    }

    public void clear() {
        undoStack.clear();
        redoStack.clear();
    }
}
