package com.neoshell.shell;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommandEngineTest {

    private final CommandEngine linux = new CommandEngine(OSType.LINUX);
    private final CommandEngine mac = new CommandEngine(OSType.MAC);
    private final CommandEngine windows = new CommandEngine(OSType.WINDOWS);

    /** Runs the lines and returns the normal text of the last one. No line may fail. */
    private static String run(CommandEngine engine, String... lines) {
        String output = "";
        for (String line : lines) {
            CommandResult result = engine.execute(line);
            assertEquals("", result.error(), line);
            output = result.output();
        }
        return output;
    }

    private static String error(CommandEngine engine, String line) {
        return engine.execute(line).error();
    }

    @Test
    void movesAroundWithPaths() {
        assertEquals("/home/student\n", run(linux, "pwd"));
        assertEquals("/home/student/Documents\n", run(linux, "cd ~/Documents", "pwd"));
        assertEquals("/home/student/Desktop\n", run(linux, "cd ../Desktop/.", "pwd"));
        assertEquals("/etc\n", run(linux, "cd /etc", "pwd"));
        assertEquals("/\n", run(linux, "cd ../../..", "pwd"));
        assertEquals("/home/student\n", run(linux, "cd", "pwd"));
        assertEquals("/Users/student\n", run(mac, "pwd"));
        assertEquals("cd: nope: No such file or directory\n", error(linux, "cd nope"));
        assertEquals("cd: notes.txt: Not a directory\n", error(linux, "cd notes.txt"));
    }

    @Test
    void showsThePromptLikeEachSystem() {
        assertEquals("~", linux.promptPath());
        run(linux, "cd Documents");
        assertEquals("~/Documents", linux.promptPath());
        run(mac, "cd Documents");
        assertEquals("Documents", mac.promptPath());
        assertEquals("C:\\Users\\Student", windows.promptPath());
        run(windows, "cd \\");
        assertEquals("C:\\", windows.promptPath());
    }

    @Test
    void writesAndAddsToFiles() {
        assertEquals("one\ntwo\n", run(linux, "echo one > list.txt", "echo two >> list.txt", "cat list.txt"));
        assertEquals("a  b\n", run(linux, "echo 'a  b' >Documents/x.txt", "cat Documents/x.txt"));
        assertTrue(run(linux, "ls > names.txt", "cat names.txt").startsWith("Desktop\nDocuments\n"));
        assertEquals("> stays\n", run(linux, "echo \"> stays\""));
        assertEquals("Write a file name after '>'.\n", error(linux, "echo hi >"));
    }

    @Test
    void copiesAndMovesIntoFolders() {
        run(linux, "cp notes.txt Documents", "mv readme.txt Documents/first.txt");
        assertEquals("first.txt  notes.txt\n", run(linux, "ls Documents"));
        run(linux, "cp -r Documents Backup");
        assertEquals("first.txt  notes.txt\n", run(linux, "ls Backup"));
        assertTrue(error(linux, "cp Documents Other").contains("cp -r"));
        assertTrue(error(linux, "mv Documents Documents/inside").contains("inside itself"));
        assertTrue(error(linux, "cp notes.txt notes.txt").contains("same"));
        assertEquals("Remember to study OS concepts!\n", run(linux, "cat notes.txt"));
    }

    @Test
    void neverReplacesAFolderWithAFile() {
        assertTrue(error(linux, "echo hi > Documents").contains("Is a directory"));
        assertTrue(error(linux, "nano Documents").contains("Is a directory"));
        assertTrue(run(linux, "ls").contains("Documents"));
    }

    @Test
    void removesSafely() {
        assertTrue(error(linux, "rm Documents").contains("rm -r"));
        assertTrue(error(linux, "rm -rf /").contains("dangerous"));
        assertTrue(error(linux, "rm -r .").contains("inside this directory"));
        run(linux, "touch Documents/a", "rm -rf nothing");
        assertTrue(error(linux, "rmdir Documents").contains("not empty"));
        run(linux, "rm -r *");
        assertEquals("", run(linux, "ls"));
    }

    @Test
    void matchesManyFilesWithAStar() {
        run(linux, "cp *.txt Desktop");
        assertEquals("notes.txt   readme.txt\n", run(linux, "ls Desktop"));
        run(windows, "del *.txt");
        assertFalse(run(windows, "dir").contains(".txt"));
    }

    @Test
    void knowsWhenLettersMatter() {
        run(linux, "echo small > a", "echo big > A");
        assertEquals("small\n", run(linux, "cat a"));
        run(mac, "echo small > a", "echo big > A");
        assertEquals("big\n", run(mac, "cat a"));
        run(mac, "mv notes.txt Notes.txt");
        assertTrue(run(mac, "ls").contains("Notes.txt"));
        assertTrue(error(linux, "LS").contains("command not found"));
    }

    @Test
    void touchKeepsTheText() {
        assertEquals("Remember to study OS concepts!\n", run(linux, "touch notes.txt", "cat notes.txt"));
    }

    @Test
    void runsWindowsCommands() {
        run(windows, "MD Work\\Plans", "cd work", "echo \"hello\" > plans\\a.txt");
        assertEquals("\"hello\"\n", run(windows, "type Plans\\a.txt"));
        assertEquals("        1 file(s) copied.\n", run(windows, "copy plans\\a.txt b.txt"));
        assertEquals("        1 file(s) moved.\n", run(windows, "move b.txt .."));
        assertEquals("C:\\Users\\Student\n", run(windows, "cd..", "cd"));
        assertTrue(error(windows, "rmdir Work").contains("not empty"));
        run(windows, "rmdir /s /q Work");
        assertTrue(error(windows, "type Work\\Plans\\a.txt").contains("cannot find"));
        assertTrue(run(windows, "dir").contains("Directory of C:\\Users\\Student"));
        assertTrue(error(windows, "ls").contains("not recognized"));
        assertTrue(error(windows, "echo hi > a:b").contains("syntax is incorrect"));
    }

    @Test
    void completesNames() {
        assertEquals("cat notes.txt ", linux.complete("cat no"));
        assertEquals("cd D", linux.complete("cd D"));
        assertEquals("cd Documents/", linux.complete("cd Doc"));
        assertEquals("whoami ", linux.complete("who"));
        run(linux, "mkdir 'My Notes'");
        assertEquals("cd My\\ Notes/", linux.complete("cd My"));
        assertEquals("cd Documents\\", windows.complete("cd doc"));
    }

    @Test
    void remembersOldCommands() {
        run(linux, "pwd", "ls");
        assertEquals("ls", linux.previousCommand());
        assertEquals("pwd", linux.previousCommand());
        assertEquals("pwd", linux.previousCommand());
        assertEquals("ls", linux.nextCommand());
        assertEquals("", linux.nextCommand());
    }

    @Test
    void opensTheEditorWithoutMakingTheFile() {
        CommandResult result = linux.execute("nano new.txt");
        assertEquals(CommandResult.Action.EDIT, result.action());
        assertEquals("new.txt", result.path());
        assertFalse(linux.files().exists("new.txt"));
        assertTrue(error(linux, "nano nowhere/new.txt").contains("No such file"));
    }

    @Test
    void explainsWhatItCannotDo() {
        assertTrue(error(linux, "ls | wc").contains("does not know '|'"));
        assertTrue(error(linux, "ls -z").contains("option -z"));
    }
}
