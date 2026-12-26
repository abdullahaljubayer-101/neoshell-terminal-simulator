package com.neoshell.ui;

import com.neoshell.shell.CommandEngine;
import com.neoshell.shell.CommandResult;
import com.neoshell.shell.OSType;

import javax.swing.JFrame;
import javax.swing.JPanel;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

/** The terminal window. It shows the prompt, runs the typed lines and opens the editor. */
public class TerminalWindow extends JFrame implements TerminalPane.Listener {

    private static final String TERMINAL = "terminal";
    private static final String EDITOR = "editor";

    private final OSType os;
    private final Theme theme;
    private final CommandEngine engine;
    private final TerminalPane terminal;
    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);

    public TerminalWindow(OSType os) {
        super("NeoShell: " + os.label + " (" + os.shell + ")");
        this.os = os;
        theme = Theme.of(os);
        engine = new CommandEngine(os);
        terminal = new TerminalPane(theme, this);

        content.add(ThinScrollBar.wrap(terminal, theme.background()), TERMINAL);
        setContentPane(content);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(900, 580);
        setMinimumSize(new Dimension(620, 360));
        setLocationRelativeTo(null);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                new StartScreen().setVisible(true);
            }
        });

        terminal.print("NeoShell practice terminal, " + os.label + " style. Nothing here touches your real files.\n", theme.accent(), false);
        terminal.print("Type help to see the commands.\n\n", theme.text(), false);
        showPrompt();
        terminal.requestFocusInWindow();
    }

    // Keys from the terminal

    @Override
    public void enter(String line) {
        CommandResult result = engine.execute(line);
        switch (result.action()) {
            case PRINT -> {
                printOutput(result.output());
                terminal.print(result.error(), theme.error(), false);
                if (os == OSType.WINDOWS && !line.isBlank()) terminal.print("\n", theme.text(), false);
            }
            case CLEAR -> terminal.clearScreen();
            case EDIT -> {
                openEditor(result.path());
                return;
            }
            case EXIT -> {
                dispose();
                return;
            }
        }
        showPrompt();
    }

    @Override
    public String previous() {
        return engine.previousCommand();
    }

    @Override
    public String next() {
        return engine.nextCommand();
    }

    @Override
    public String complete(String line) {
        return engine.complete(line);
    }

    @Override
    public void cancel() {
        terminal.print("^C\n", theme.text(), false);
        showPrompt();
    }

    @Override
    public void clear() {
        terminal.clearScreen();
        showPrompt();
    }

    // Printing

    private void showPrompt() {
        String path = engine.promptPath();
        if (!terminal.atLineStart()) terminal.print("\n", theme.text(), false);
        switch (os) {
            case WINDOWS -> terminal.print(path + ">", theme.text(), false);
            case MAC -> terminal.print("student@mac " + path + " % ", theme.text(), false);
            case LINUX -> {
                terminal.print("student@neoshell", theme.user(), true);
                terminal.print(":", theme.text(), false);
                terminal.print(path, theme.folder(), true);
                terminal.print("$ ", theme.text(), false);
            }
        }
    }

    /** Folder names come between two marks, so they can get their own color. */
    private void printOutput(String output) {
        boolean folder = false;
        for (String part : output.split("[" + CommandResult.FOLDER_START + CommandResult.FOLDER_END + "]")) {
            Color color = folder ? theme.folder() : theme.text();
            if (!part.isEmpty()) terminal.print(part, color, folder && os == OSType.LINUX);
            folder = !folder;
        }
    }

    // Editor

    private void openEditor(String path) {
        NanoEditor editor = new NanoEditor(path, engine.files(), theme, this::closeEditor);
        content.add(editor, EDITOR);
        cards.show(content, EDITOR);
        editor.focus();
    }

    private void closeEditor() {
        content.remove(content.getComponentCount() - 1);
        cards.show(content, TERMINAL);
        showPrompt();
        terminal.requestFocusInWindow();
    }
}
