package com.neoshell.shell;

import com.neoshell.shell.CommandResult.Action;
import com.neoshell.shell.VirtualFileSystem.Node;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The Windows CMD commands. */
class WindowsShell extends Shell {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MM/dd/yyyy  hh:mm a", Locale.US);
    private static final String WRONG_SYNTAX = "The syntax of the command is incorrect.";

    private String command;
    private final List<String> paths = new ArrayList<>();
    private String flags = "";

    WindowsShell(VirtualFileSystem files) {
        super(OSType.WINDOWS, files);
    }

    @Override
    List<String> commandNames() {
        return List.of("cd", "cls", "copy", "del", "dir", "echo", "exit", "help", "mkdir", "move", "nano",
                "rmdir", "type", "ver", "whoami");
    }

    @Override
    String describe(String command, String path, FileException.Problem problem) {
        return problem.message(os);
    }

    @Override
    Action run(CommandLine line) {
        command = line.name().toLowerCase(Locale.ROOT);
        splitFlags(command.equals("dir") ? line.words().stream().map(CommandLine.Word::text).toList() : expand(line.words()));

        switch (command) {
            case "dir" -> list(line.file() != null);
            case "cd" -> changeFolder();
            case "mkdir", "md" -> { if (needs(1)) paths.forEach(p -> attempt(command, p, () -> makeFolder(p))); }
            case "rmdir", "rd" -> { if (needs(1)) paths.forEach(p -> attempt(command, p, () -> removeFolder(p))); }
            case "del" -> { if (needs(1)) paths.forEach(p -> attempt(command, p, () -> delete(p))); }
            case "type" -> { if (needs(1)) paths.forEach(p -> attempt(command, p, () -> output.append(files.read(p)))); }
            case "copy" -> { if (needs(2)) copyOrMove(true); }
            case "move" -> { if (needs(2)) copyOrMove(false); }
            case "echo" -> print(line.text().isEmpty() ? "ECHO is on." : line.text());
            case "echo." -> print("");
            case "ver" -> print("Microsoft Windows [simulated by NeoShell]");
            case "whoami" -> print("neoshell\\student");
            case "help" -> help();
            case "cls" -> { return Action.CLEAR; }
            case "exit" -> { return Action.EXIT; }
            default -> fail("'" + line.name() + "' is not recognized as an internal or external command,\n"
                    + "operable program or batch file.");
        }
        return Action.PRINT;
    }

    private void splitFlags(List<String> words) {
        paths.clear();
        flags = "";
        for (String word : words) {
            if (word.matches("(/[A-Za-z])+")) flags += word.toLowerCase(Locale.ROOT);
            else paths.add(word);
        }
    }

    private boolean needs(int count) {
        if (paths.size() < count) fail(WRONG_SYNTAX);
        return paths.size() >= count;
    }

    // Commands

    private void list(boolean toFile) {
        String path = paths.isEmpty() ? "." : paths.get(0);
        String pattern = null;
        if (path.matches(".*[*?].*")) {
            int cut = Math.max(path.lastIndexOf('\\'), path.lastIndexOf('/')) + 1;
            pattern = path.substring(cut);
            path = cut == 0 ? "." : path.substring(0, cut);
        }

        Node folder;
        List<Node> nodes = new ArrayList<>();
        try {
            Node found = files.find(path);
            folder = found.isFolder() ? found : files.find(path + "\\..");
            if (found.isFolder()) nodes.addAll(found.children());
            else nodes.add(found);
        } catch (FileException e) {
            fail("File Not Found");
            return;
        }
        if (pattern != null) {
            String wanted = pattern;
            nodes.removeIf(node -> !matchesName(wanted, node.name()));
        }

        print(" Volume in drive C has no label.\n");
        print(" Directory of " + files.pathOf(folder) + "\n");
        if (nodes.isEmpty() && pattern != null) {
            fail("File Not Found");
            return;
        }

        boolean dots = pattern == null && !files.pathOf(folder).equals("C:\\") && files.find(path).isFolder();
        if (dots) {
            print(row(folder.modified(), "<DIR>", "", "."));
            print(row(folder.modified(), "<DIR>", "", ".."));
        }
        int fileCount = 0;
        int bytes = 0;
        for (Node node : nodes) {
            if (node.isFolder()) {
                String name = toFile ? node.name() : CommandResult.FOLDER_START + node.name() + CommandResult.FOLDER_END;
                print(row(node.modified(), "<DIR>", "", name));
            } else {
                print(row(node.modified(), "", String.valueOf(node.size()), node.name()));
                fileCount++;
                bytes += node.size();
            }
        }
        print("%16d File(s) %14d bytes".formatted(fileCount, bytes));
        print("%16d Dir(s)".formatted(nodes.size() - fileCount + (dots ? 2 : 0)));
    }

    private String row(LocalDateTime time, String type, String size, String name) {
        return "%s    %-5s %8s %s".formatted(DATE.format(time), type, size, name);
    }

    private void changeFolder() {
        if (paths.isEmpty()) {
            print(files.currentPath());
            return;
        }
        // CMD lets you write "cd My Folder" without quotes.
        String path = String.join(" ", paths);
        try {
            files.changeFolder(path);
        } catch (FileException e) {
            fail(e.problem == FileException.Problem.NOT_FOUND
                    ? "The system cannot find the path specified."
                    : e.problem.message(os));
        }
    }

    private void makeFolder(String path) {
        if (files.exists(path)) throw new FileException(FileException.Problem.ALREADY_EXISTS);
        files.makeFolders(path);
    }

    private void removeFolder(String path) {
        if (!files.findFolder(path).children().isEmpty() && !flags.contains("/s"))
            fail("The directory is not empty. Use RMDIR /S to remove everything in it.");
        else files.remove(path);
    }

    private void delete(String path) {
        if (files.find(path).isFolder()) fail(path + " is a folder. Use RMDIR to remove it.");
        else files.remove(path);
    }

    private void copyOrMove(boolean copy) {
        String target = paths.get(paths.size() - 1);
        List<String> sources = paths.subList(0, paths.size() - 1);
        if (sources.size() > 1 && !(files.exists(target) && files.find(target).isFolder())) {
            fail(WRONG_SYNTAX);
            return;
        }

        int fileCount = 0;
        int folderCount = 0;
        for (String source : sources) {
            boolean folder = files.exists(source) && files.find(source).isFolder();
            if (copy && folder) {
                fail("COPY only copies files. " + source + " is a folder.");
                continue;
            }
            boolean done = attempt(command, source, () -> {
                if (copy) files.copy(source, target);
                else files.move(source, target);
            });
            if (done && folder) folderCount++;
            else if (done) fileCount++;
        }
        if (folderCount > 0) print("%9d dir(s) moved.".formatted(folderCount));
        if (fileCount > 0 || folderCount == 0) print("%9d file(s) %s.".formatted(fileCount, copy ? "copied" : "moved"));
    }

    private void help() {
        output.append("""
                NeoShell commands for Windows CMD

                  DIR [path]             List files and folders
                  CD <path>              Change folder (CD .. goes up, CD shows where you are)
                  MKDIR <folder>         Make a folder
                  RMDIR [/S] <folder>    Remove an empty folder, or everything in it with /S
                  TYPE <file>            Show what is in a file
                  NANO <file>            Edit a file (not in real CMD, added for practice)
                  ECHO <text>            Print text
                  COPY <from> <to>       Copy a file
                  MOVE <from> <to>       Move or rename
                  DEL <file>             Delete a file
                  VER, WHOAMI            Show the version, show the user
                  CLS, EXIT              Clear the screen, go to the start screen

                Add > file.txt to save the output, or >> file.txt to add to a file.
                Use *.txt to pick many files. Press Tab to complete and Up for old commands.
                """);
    }
}
