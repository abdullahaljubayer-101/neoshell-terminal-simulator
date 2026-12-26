package com.neoshell.shell;

/** A command could not do its job. The message is what the user sees. */
public class ShellException extends RuntimeException {
    public ShellException(String message) {
        super(message);
    }
}
