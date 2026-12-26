package com.neoshell.shell;

import java.util.ArrayList;
import java.util.List;

/**
 * One typed line, split into its parts.
 *
 * @param name   the command, for example "ls"
 * @param words  everything after the command
 * @param text   everything after the command as it was typed (Windows echo needs it)
 * @param file   the file after ">" or ">>", or null
 * @param append true for ">>"
 */
public record CommandLine(String name, List<Word> words, String text, String file, boolean append) {

    /** A word, and if it has a * or ? that should match file names. */
    public record Word(String text, boolean pattern) {}

    public static CommandLine parse(String line, OSType os, String home) {
        return new Parser(os == OSType.WINDOWS ? spaceAfterCommand(line) : line, os, home).parse();
    }

    /** In CMD, "cd.." and "dir/w" work without a space. */
    private static String spaceAfterCommand(String line) {
        return line.replaceFirst("(?i)^(cd|dir|rmdir|rd|del|mkdir|md|copy|move|type)(?=[./\\\\])", "$1 ");
    }

    private static class Parser {
        private final String line;
        private final boolean windows;
        private final String home;

        private final List<Word> words = new ArrayList<>();
        private final StringBuilder word = new StringBuilder();
        private boolean started;
        private boolean quoted;
        private boolean pattern;

        private int nameEnd = -1;
        private int redirectStart = -1;
        private int redirectWord = -1;
        private boolean append;

        Parser(String line, OSType os, String home) {
            this.line = line;
            this.windows = os == OSType.WINDOWS;
            this.home = home;
        }

        CommandLine parse() {
            for (int i = 0; i < line.length(); i++) {
                char c = line.charAt(i);

                if (c == '"' || c == '\'' && !windows) {
                    i = readQuoted(c, i + 1);
                } else if (c == '\\' && !windows && i + 1 < line.length()) {
                    add(line.charAt(++i));
                    quoted = true;
                } else if (c == ' ' || c == '\t') {
                    endWord(i);
                } else if (c == '>') {
                    endWord(i);
                    if (redirectStart >= 0) throw new ShellException("NeoShell can save to one file at a time.");
                    append = i + 1 < line.length() && line.charAt(i + 1) == '>';
                    redirectStart = i;
                    redirectWord = words.size();
                    if (append) i++;
                } else if ("|&;<".indexOf(c) >= 0 && !(windows && c == ';')) {
                    throw new ShellException("NeoShell does not know '" + c + "' yet. Please run one command at a time.");
                } else {
                    if (c == '*' || c == '?') pattern = true;
                    add(c);
                }
            }
            endWord(line.length());
            return build();
        }

        private int readQuoted(char quote, int start) {
            int end = start;
            while (end < line.length() && line.charAt(end) != quote) {
                boolean escaped = quote == '"' && !windows && line.charAt(end) == '\\'
                        && end + 1 < line.length() && "\"\\".indexOf(line.charAt(end + 1)) >= 0;
                if (escaped) end++;
                word.append(line.charAt(end++));
            }
            if (end >= line.length() && !windows) throw new ShellException("A closing " + quote + " is missing.");
            started = true;
            quoted = true;
            return end;
        }

        private void add(char c) {
            word.append(c);
            started = true;
        }

        private void endWord(int position) {
            if (!started) return;
            String text = word.toString();
            if (!windows && !quoted && (text.equals("~") || text.startsWith("~/"))) text = home + text.substring(1);
            words.add(new Word(text, pattern));
            if (nameEnd < 0) nameEnd = position;

            word.setLength(0);
            started = quoted = pattern = false;
        }

        private CommandLine build() {
            String file = null;
            if (redirectStart >= 0) {
                if (redirectWord >= words.size())
                    throw new ShellException("Write a file name after '" + (append ? ">>" : ">") + "'.");
                file = words.remove(redirectWord).text();
            }
            if (words.isEmpty()) throw new ShellException("Write a command before '>'.");

            int textEnd = redirectStart >= 0 ? redirectStart : line.length();
            String text = nameEnd < textEnd ? line.substring(nameEnd, textEnd).strip() : "";
            String name = words.remove(0).text();
            return new CommandLine(name, List.copyOf(words), text, file, append);
        }
    }
}
