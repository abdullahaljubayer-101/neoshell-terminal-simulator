package com.neoshell.shell;

import com.neoshell.shell.VirtualFileSystem.Node;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** The part that UnixShell and WindowsShell share. */
abstract class Shell {

    protected final OSType os;
    protected final VirtualFileSystem files;
    protected final StringBuilder output = new StringBuilder();
    protected final StringBuilder errors = new StringBuilder();

    Shell(OSType os, VirtualFileSystem files) {
        this.os = os;
        this.files = files;
    }

    /** All command names, for the Tab key. */
    abstract List<String> commandNames();

    /** Runs one command and says what the window should do next. */
    abstract CommandResult.Action run(CommandLine line);

    /** How an error about one file looks. */
    abstract String describe(String command, String path, FileException.Problem problem);

    protected void print(String text) {
        output.append(text).append('\n');
    }

    protected void fail(String text) {
        errors.append(text).append('\n');
    }

    /** Runs a step for one path. An error is printed and the other paths still get their turn. */
    protected boolean attempt(String command, String path, Runnable step) {
        try {
            step.run();
            return true;
        } catch (FileException e) {
            fail(describe(command, path, e.problem));
            return false;
        }
    }

    /** Turns words like *.txt into the file names that match. */
    protected List<String> expand(List<CommandLine.Word> words) {
        List<String> result = new ArrayList<>();
        for (CommandLine.Word word : words) {
            List<String> matches = word.pattern() ? matches(word.text()) : List.of();
            if (matches.isEmpty()) result.add(word.text());
            else result.addAll(matches);
        }
        return result;
    }

    private List<String> matches(String path) {
        int cut = Math.max(path.lastIndexOf('/'), os == OSType.WINDOWS ? path.lastIndexOf('\\') : -1) + 1;
        String folder = path.substring(0, cut);
        String name = path.substring(cut);
        if (!files.exists(folder) || !files.find(folder).isFolder()) return List.of();

        List<String> result = new ArrayList<>();
        for (Node node : files.find(folder).children())
            if (matchesName(name, node.name())) result.add(folder + node.name());
        return result;
    }

    protected boolean matchesName(String pattern, String name) {
        if (os == OSType.WINDOWS && pattern.equals("*.*")) return true;
        if (os != OSType.WINDOWS && name.startsWith(".") && !pattern.startsWith(".")) return false;

        StringBuilder regex = new StringBuilder();
        for (char c : pattern.toCharArray())
            regex.append(c == '*' ? ".*" : c == '?' ? "." : Pattern.quote(String.valueOf(c)));
        return Pattern.compile(regex.toString(), os == OSType.LINUX ? 0 : Pattern.CASE_INSENSITIVE)
                .matcher(name).matches();
    }
}
