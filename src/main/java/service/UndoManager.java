package service;

import model.OperationResult;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.Supplier;

/**
 * A stack of "undo" actions (the Command pattern). Each delete pushes an entry that knows how to
 * put things back. The newest entry is undone first, so restores always happen in the right order.
 */
public class UndoManager {
    public static final int LIMIT = 20;

    /** One undoable step: a label for the user and the code that reverses it. */
    public record Entry(String label, Supplier<OperationResult> undo) { }

    private final Deque<Entry> stack = new ArrayDeque<>();

    public void push(String label, Supplier<OperationResult> undo) {
        stack.addFirst(new Entry(label, undo));
        while (stack.size() > LIMIT) stack.removeLast(); // forget the oldest
    }

    public boolean canUndo() {
        return !stack.isEmpty();
    }

    /** Label of what Undo would reverse, or "" when there is nothing. */
    public String peekLabel() {
        return stack.isEmpty() ? "" : stack.peekFirst().label();
    }

    public int size() {
        return stack.size();
    }

    public OperationResult undo() {
        Entry e = stack.pollFirst();
        if (e == null) return OperationResult.fail("Nothing to undo.");
        return e.undo().get();
    }

    public void clear() {
        stack.clear();
    }
}
