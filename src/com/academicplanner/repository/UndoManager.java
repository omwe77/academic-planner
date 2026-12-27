package com.academicplanner.repository;

import com.academicplanner.model.UndoAction;
import java.util.Stack;

// LIFO undo/redo history using two Stacks. New actions clear the redo stack.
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
     * Reverses the most recent action without changing stacks if execution fails.
     *
     * @return true when something was undone
     */
    public boolean undo() {
        if (undoStack.isEmpty()) {
            return false;
        }
        UndoAction action = undoStack.peek();
        if (!action.executeUndo()) {
            return false;
        }
        undoStack.pop();
        redoStack.push(action);
        return true;
    }

    /**
     * Re-applies the most recently undone action without changing stacks if execution fails.
     *
     * @return true when something was redone
     */
    public boolean redo() {
        if (redoStack.isEmpty()) {
            return false;
        }
        UndoAction action = redoStack.peek();
        if (!action.executeRedo()) {
            return false;
        }
        redoStack.pop();
        undoStack.push(action);
        return true;
    }

    public void clear() {
        undoStack.clear();
        redoStack.clear();
    }
}
