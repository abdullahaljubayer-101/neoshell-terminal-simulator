package com.neoshell.shell;

import com.neoshell.shell.CommandResult.Action;
import com.neoshell.shell.VirtualFileSystem.Node;

import java.util.ArrayList;
import java.util.List;

/** Takes the typed line, runs it in the right shell and gives the result to the window. */
public class CommandEngine {

    private final OSType os;
    private final VirtualFileSystem files;
    private final Shell shell;

    private final List<String> history = new ArrayList<>();
    private int historyPosition;

    public CommandEngine(OSType os) {
        this.os = os;
        this.files = new VirtualFileSystem(os);
        this.shell = os == OSType.WINDOWS ? new WindowsShell(files) : new UnixShell(os, files);
    }

    public VirtualFileSystem files() {
        return files;
    }

    public CommandResult execute(String typed) {
        String input = typed.strip();
        if (input.isEmpty()) return CommandResult.print("", "");
        history.add(input);
        historyPosition = history.size();

        try {
            return run(CommandLine.parse(input, os, files.homePath()));
        } catch (ShellException e) {
            return CommandResult.error(e.getMessage());
        } catch (FileException e) {
            return CommandResult.error(e.problem.message(os));
        }
    }

    private CommandResult run(CommandLine line) {
        if (line.name().equalsIgnoreCase("nano")) return openEditor(line);

        // Like in a real shell, the file is emptied before the command starts.
        if (line.file() != null && !line.append()) files.write(line.file(), "");

        shell.output.setLength(0);
        shell.errors.setLength(0);
        Action action = shell.run(line);
        String output = shell.output.toString();

        if (action != Action.PRINT) return CommandResult.of(action);
        if (line.file() != null) {
            files.append(line.file(), output);
            output = "";
        }
        return CommandResult.print(output, shell.errors.toString());
    }

    private CommandResult openEditor(CommandLine line) {
        if (line.words().size() != 1) return CommandResult.error("nano: write one file name, like nano notes.txt");
        String path = line.words().get(0).text();
        try {
            if (files.exists(path)) files.read(path);
            else {
                // Check that the file can be made here, but only save it when the user does.
                files.write(path, "");
                files.remove(path);
            }
            return CommandResult.edit(path);
        } catch (FileException e) {
            return CommandResult.error("nano: " + path + ": " + e.problem.message(os));
        }
    }

    // Prompt

    /** The path for the prompt. The home folder is shown as ~ on Linux, and macOS shows only the folder name. */
    public String promptPath() {
        String path = files.currentPath();
        if (os == OSType.WINDOWS) return path;
        String home = files.homePath();
        if (path.equals(home)) return "~";
        if (os == OSType.MAC) return path.equals("/") ? "/" : files.current().name();
        return path.startsWith(home + "/") ? "~" + path.substring(home.length()) : path;
    }

    // Old commands

    public String previousCommand() {
        historyPosition = Math.max(0, historyPosition - 1);
        return history.isEmpty() ? "" : history.get(historyPosition);
    }

    public String nextCommand() {
        historyPosition = Math.min(history.size(), historyPosition + 1);
        return historyPosition == history.size() ? "" : history.get(historyPosition);
    }

    // Tab key

    /** Finishes the last word of the line if only one name fits, or as far as all names agree. */
    public String complete(String line) {
        if (line.indexOf('"') >= 0 || line.indexOf('\'') >= 0) return line;

        int wordStart = lastWordStart(line);
        String word = line.substring(wordStart);
        List<String> choices = new ArrayList<>();
        int nameStart = 0;

        if (line.substring(0, wordStart).isBlank()) {
            for (String name : shell.commandNames()) if (startsWith(name, word)) choices.add(name + " ");
        } else {
            nameStart = Math.max(word.lastIndexOf('/'), os == OSType.WINDOWS ? word.lastIndexOf('\\') : -1) + 1;
            String folder = plain(word.substring(0, nameStart));
            String start = plain(word.substring(nameStart));
            if (!files.exists(folder) || !files.find(folder).isFolder()) return line;
            for (Node node : files.find(folder).children())
                if (startsWith(node.name(), start) && (start.startsWith(".") || !node.name().startsWith(".")))
                    choices.add(node.name() + (node.isFolder() ? files.separator() : " "));
        }
        if (choices.isEmpty()) return line;

        String common = choices.get(0);
        for (String choice : choices) while (!startsWith(choice, common)) common = common.substring(0, common.length() - 1);
        if (common.length() <= plain(word.substring(nameStart)).length()) return line;
        return line.substring(0, wordStart) + withSpaces(word.substring(0, nameStart), common);
    }

    private int lastWordStart(String line) {
        for (int i = line.length() - 1; i >= 0; i--)
            if (line.charAt(i) == ' ' && !(os != OSType.WINDOWS && i > 0 && line.charAt(i - 1) == '\\')) return i + 1;
        return 0;
    }

    /** "~/My\ Folder" becomes "/home/student/My Folder". */
    private String plain(String text) {
        if (os == OSType.WINDOWS) return text;
        String clean = text.replace("\\ ", " ");
        return clean.startsWith("~/") ? files.homePath() + clean.substring(1) : clean;
    }

    /** A space inside a name needs a backslash on macOS and Linux, and quotes on Windows. */
    private String withSpaces(String folder, String name) {
        String end = name.endsWith(" ") ? " " : "";
        String body = name.substring(0, name.length() - end.length());
        if (!body.contains(" ")) return folder + name;
        return os == OSType.WINDOWS ? '"' + folder + body + '"' + end : folder + body.replace(" ", "\\ ") + end;
    }

    private boolean startsWith(String name, String start) {
        return name.regionMatches(os != OSType.LINUX, 0, start, 0, start.length());
    }
}
