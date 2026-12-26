package com.neoshell.shell;

import com.neoshell.shell.CommandResult.Action;
import com.neoshell.shell.VirtualFileSystem.Node;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The macOS and Linux commands. */
class UnixShell extends Shell {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MMM dd HH:mm", Locale.US);
    private static final int SCREEN_WIDTH = 80;

    private String command;
    private final List<String> paths = new ArrayList<>();
    private final StringBuilder flags = new StringBuilder();

    UnixShell(OSType os, VirtualFileSystem files) {
        super(os, files);
    }

    @Override
    List<String> commandNames() {
        return List.of("cat", "cd", "clear", "cp", "echo", "exit", "help", "ls", "mkdir", "mv", "nano",
                "pwd", "rm", "rmdir", "touch", "uname", "whoami");
    }

    @Override
    String describe(String command, String path, FileException.Problem problem) {
        return command + ": " + path + ": " + problem.message(os);
    }

    @Override
    Action run(CommandLine line) {
        command = line.name();
        List<String> words = expand(line.words());
        splitFlags(words);

        switch (command) {
            case "ls" -> { if (known("la1")) list(line.file() != null); }
            case "cd" -> changeFolder();
            case "pwd" -> print(files.currentPath());
            case "mkdir" -> { if (known("p") && needs(1)) makeFolders(); }
            case "rmdir" -> { if (known("") && needs(1)) removeEmptyFolders(); }
            case "touch" -> { if (known("") && needs(1)) paths.forEach(p -> attempt(command, p, () -> files.touch(p))); }
            case "cat" -> { if (known("") && needs(1)) paths.forEach(p -> attempt(command, p, () -> output.append(files.read(p)))); }
            case "cp" -> { if (known("rR") && needs(2)) copyOrMove(true); }
            case "mv" -> { if (known("f") && needs(2)) copyOrMove(false); }
            case "rm" -> { if (known("rRf") && (has('f') && paths.isEmpty() || needs(1))) remove(); }
            case "echo" -> echo(words);
            case "whoami" -> print("student");
            case "uname" -> print(systemName());
            case "help" -> help();
            case "clear" -> { return Action.CLEAR; }
            case "exit" -> { return Action.EXIT; }
            default -> fail(os == OSType.MAC ? "zsh: command not found: " + command : command + ": command not found");
        }
        return Action.PRINT;
    }

    // Flags and checks

    private void splitFlags(List<String> words) {
        paths.clear();
        flags.setLength(0);
        for (String word : words) {
            if (word.length() > 1 && word.startsWith("-")) flags.append(word.substring(1));
            else paths.add(word);
        }
    }

    private boolean has(char flag) {
        return flags.indexOf(String.valueOf(flag)) >= 0;
    }

    private boolean known(String allowed) {
        for (char flag : flags.toString().toCharArray()) {
            if (allowed.indexOf(flag) >= 0) continue;
            fail(command + ": NeoShell does not know the option -" + flag);
            return false;
        }
        return true;
    }

    private boolean needs(int count) {
        if (paths.size() >= count) return true;
        fail(count == 2 && paths.size() == 1
                ? command + ": missing destination after '" + paths.get(0) + "'"
                : command + ": missing file name");
        return false;
    }

    // Commands

    private void list(boolean toFile) {
        if (paths.isEmpty()) paths.add(".");

        List<Node> single = new ArrayList<>();
        List<String> folders = new ArrayList<>();
        for (String path : paths)
            attempt(command, path, () -> {
                Node node = files.find(path);
                if (node.isFolder()) folders.add(path);
                else single.add(node);
            });

        printNodes(single, toFile);
        for (String path : folders) {
            if (paths.size() > 1) print((output.isEmpty() ? "" : "\n") + path + ":");
            List<Node> nodes = new ArrayList<>(files.find(path).children());
            if (!has('a')) nodes.removeIf(node -> node.name().startsWith("."));
            if (has('l')) print("total " + nodes.size());
            printNodes(nodes, toFile);
        }
    }

    private void printNodes(List<Node> nodes, boolean toFile) {
        if (nodes.isEmpty()) return;
        if (has('l')) {
            for (Node node : nodes)
                print("%s  1 student  student  %5d %s %s".formatted(
                        node.isFolder() ? "drwxr-xr-x" : "-rw-r--r--",
                        node.isFolder() ? 4096 : node.size(),
                        DATE.format(node.modified()),
                        showName(node, toFile)));
            return;
        }
        if (toFile || has('1')) {
            for (Node node : nodes) print(showName(node, toFile));
            return;
        }

        // Fill the columns from top to bottom, like the real ls.
        int width = nodes.stream().mapToInt(node -> node.name().length()).max().orElse(0) + 2;
        int columns = Math.max(1, SCREEN_WIDTH / width);
        int rows = (nodes.size() + columns - 1) / columns;
        for (int row = 0; row < rows; row++) {
            StringBuilder text = new StringBuilder();
            for (int i = row; i < nodes.size(); i += rows) {
                Node node = nodes.get(i);
                text.append(showName(node, false));
                if (i + rows < nodes.size()) text.append(" ".repeat(width - node.name().length()));
            }
            print(text.toString());
        }
    }

    private String showName(Node node, boolean toFile) {
        return node.isFolder() && !toFile ? CommandResult.FOLDER_START + node.name() + CommandResult.FOLDER_END : node.name();
    }

    private void changeFolder() {
        if (paths.size() > 1) {
            fail("cd: too many arguments");
            return;
        }
        String path = paths.isEmpty() ? files.homePath() : paths.get(0);
        attempt(command, path, () -> files.changeFolder(path));
    }

    private void makeFolders() {
        for (String path : paths)
            attempt(command, path, () -> {
                if (has('p')) files.makeFolders(path);
                else files.makeFolder(path);
            });
    }

    private void removeEmptyFolders() {
        for (String path : paths)
            attempt(command, path, () -> {
                if (!files.findFolder(path).children().isEmpty())
                    throw new FileException(FileException.Problem.NOT_EMPTY);
                files.remove(path);
            });
    }

    private void copyOrMove(boolean copy) {
        String target = paths.get(paths.size() - 1);
        List<String> sources = paths.subList(0, paths.size() - 1);
        if (sources.size() > 1 && !(files.exists(target) && files.find(target).isFolder())) {
            fail(command + ": " + target + ": Not a directory");
            return;
        }
        for (String source : sources)
            attempt(command, source, () -> {
                if (!copy) {
                    files.move(source, target);
                } else if (files.find(source).isFolder() && !has('r') && !has('R')) {
                    fail("cp: " + source + " is a directory. Use cp -r to copy it.");
                } else {
                    files.copy(source, target);
                }
            });
    }

    private void remove() {
        for (String path : paths) {
            if (has('f') && !files.exists(path)) continue;
            attempt(command, path, () -> {
                Node node = files.find(path);
                boolean recursive = has('r') || has('R');
                if (node.isFolder() && !recursive) fail("rm: " + path + ": is a directory. Use rm -r to remove it.");
                else if (files.pathOf(node).equals("/")) fail("rm: it is dangerous to operate recursively on '/'");
                else files.remove(path);
            });
        }
    }

    private void echo(List<String> words) {
        boolean sameLine = !words.isEmpty() && words.get(0).equals("-n");
        String text = String.join(" ", sameLine ? words.subList(1, words.size()) : words);
        output.append(text).append(sameLine ? "" : "\n");
    }

    private String systemName() {
        String name = os == OSType.MAC ? "Darwin" : "Linux";
        return has('a') ? name + " neoshell 1.0 (simulated by NeoShell)" : name;
    }

    private void help() {
        output.append("""
                NeoShell commands for %s

                  ls [-l] [-a] [path]    List files and folders
                  cd <path>              Change folder (cd .. goes up, cd goes home)
                  pwd                    Show the folder you are in
                  mkdir [-p] <folder>    Make a folder
                  rmdir <folder>         Remove an empty folder
                  touch <file>           Make an empty file
                  cat <file>             Show what is in a file
                  nano <file>            Edit a file
                  echo <text>            Print text
                  cp [-r] <from> <to>    Copy a file, or a folder with -r
                  mv <from> <to>         Move or rename
                  rm [-r] <path>         Remove a file, or a folder with -r
                  whoami, uname          Show the user, show the system
                  clear, exit            Clear the screen, go to the start screen

                Add > file.txt to save the output, or >> file.txt to add to a file.
                Use *.txt to pick many files. Press Tab to complete and Up for old commands.
                """.formatted(os.label));
    }
}
