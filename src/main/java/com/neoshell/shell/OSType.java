package com.neoshell.shell;

/** The three systems NeoShell can imitate. */
public enum OSType {
    WINDOWS("Windows", "CMD"),
    MAC("macOS", "Zsh"),
    LINUX("Linux", "Bash");

    public final String label;
    public final String shell;

    OSType(String label, String shell) {
        this.label = label;
        this.shell = shell;
    }
}
