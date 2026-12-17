package model;

/**
 * The outcome of an action: did it work, and what should we tell the user?
 * Services return this instead of printing, so the terminal app and the
 * graphical app can each show the message in their own way.
 */
public record OperationResult(boolean success, String message) {

    public static OperationResult ok(String message) {
        return new OperationResult(true, message);
    }

    public static OperationResult fail(String message) {
        return new OperationResult(false, message);
    }
}
