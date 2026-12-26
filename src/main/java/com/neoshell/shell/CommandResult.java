package com.neoshell.shell;

/**
 * What a command gives back to the window.
 *
 * @param action what the window should do
 * @param output normal text
 * @param error  error text, shown in red
 * @param path   the file to open, only for EDIT
 */
public record CommandResult(Action action, String output, String error, String path) {

    /** Marks around folder names, so the window can color them. */
    public static final char FOLDER_START = '\u0001';
    public static final char FOLDER_END = '\u0002';

    public enum Action { PRINT, CLEAR, EDIT, EXIT }

    public static CommandResult print(String output, String error) {
        return new CommandResult(Action.PRINT, output, error, null);
    }

    public static CommandResult error(String message) {
        return print("", message + "\n");
    }

    public static CommandResult edit(String path) {
        return new CommandResult(Action.EDIT, "", "", path);
    }

    public static CommandResult of(Action action) {
        return new CommandResult(action, "", "", null);
    }
}
