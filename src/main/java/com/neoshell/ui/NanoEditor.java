package com.neoshell.ui;

import com.neoshell.shell.FileException;
import com.neoshell.shell.VirtualFileSystem;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.FlowLayout;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;

/** A small editor that works like nano. It saves only to the virtual file system. */
class NanoEditor extends JPanel {

    private final String path;
    private final VirtualFileSystem files;
    private final Theme theme;
    private final Runnable onClose;

    private final JTextArea area = new JTextArea();
    private final JLabel state = new JLabel("", JLabel.RIGHT);
    private final JLabel message = new JLabel(" ", JLabel.CENTER);
    private final JPanel shortcuts = new JPanel(new FlowLayout(FlowLayout.LEFT, 14, 6));

    private boolean modified;
    private boolean asking;

    NanoEditor(String path, VirtualFileSystem files, Theme theme, Runnable onClose) {
        super(new BorderLayout());
        this.path = path;
        this.files = files;
        this.theme = theme;
        this.onClose = onClose;

        add(titleBar(), BorderLayout.NORTH);
        add(ThinScrollBar.wrap(area, theme.background()), BorderLayout.CENTER);
        add(bottom(), BorderLayout.SOUTH);
        setUpArea();
        showEditKeys();
    }

    void focus() {
        area.requestFocusInWindow();
    }

    // Parts of the screen

    private JPanel titleBar() {
        JLabel name = new JLabel("  nano   " + path);
        for (JLabel label : new JLabel[]{name, state}) {
            label.setFont(theme.font());
            label.setForeground(theme.background());
        }
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(theme.text());
        bar.setBorder(BorderFactory.createEmptyBorder(3, 6, 3, 14));
        bar.add(name, BorderLayout.WEST);
        bar.add(state, BorderLayout.EAST);
        return bar;
    }

    private JPanel bottom() {
        message.setFont(theme.font());
        message.setForeground(theme.accent());
        shortcuts.setBackground(theme.background());

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setBackground(theme.background());
        bottom.add(message, BorderLayout.NORTH);
        bottom.add(shortcuts, BorderLayout.SOUTH);
        return bottom;
    }

    private void setUpArea() {
        boolean exists = files.exists(path);
        area.setText(exists ? files.read(path) : "");
        area.setCaretPosition(0);
        area.setFont(theme.font());
        area.setBackground(theme.background());
        area.setForeground(theme.text());
        area.setCaretColor(theme.text());
        area.setCaret(new BlockCaret());
        area.setLineWrap(true);
        area.setTabSize(4);
        area.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
        if (!exists) message.setText("[ New file ]");

        area.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                setModified(true);
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                setModified(true);
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                // only the style changed
            }
        });

        // First the usual copy and paste keys, then nano's own keys, because Ctrl+X means exit here.
        int menuKey = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        on(KeyEvent.VK_C, menuKey, area::copy);
        on(KeyEvent.VK_V, menuKey, () -> { if (!asking) area.paste(); });
        on(KeyEvent.VK_X, menuKey, () -> { if (!asking) area.cut(); });
        on(KeyEvent.VK_A, menuKey, area::selectAll);
        on(KeyEvent.VK_X, InputEvent.CTRL_DOWN_MASK, this::exit);
        on(KeyEvent.VK_S, InputEvent.CTRL_DOWN_MASK, this::save);
        on(KeyEvent.VK_O, InputEvent.CTRL_DOWN_MASK, this::save);
        on(KeyEvent.VK_ESCAPE, 0, this::cancel);
        area.addKeyListener(new KeyAdapter() {
            @Override
            public void keyTyped(KeyEvent e) {
                if (!asking) return;
                char letter = Character.toLowerCase(e.getKeyChar());
                if (letter == 'y') answer(true);
                else if (letter == 'n') answer(false);
                e.consume();
            }
        });
    }

    // Shortcuts at the bottom. They also work as buttons.

    private void showEditKeys() {
        showKeys(key("^S", "Save", this::save), key("^X", "Exit", this::exit));
    }

    private void showKeys(JButton... buttons) {
        shortcuts.removeAll();
        for (JButton button : buttons) shortcuts.add(button);
        shortcuts.revalidate();
        shortcuts.repaint();
    }

    private JButton key(String key, String name, Runnable action) {
        JButton button = new JButton(key + " " + name);
        button.setFont(theme.font());
        button.setForeground(theme.background());
        button.setBackground(theme.text());
        button.setBorder(BorderFactory.createEmptyBorder(3, 10, 3, 10));
        button.setFocusable(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.addActionListener(e -> action.run());
        return button;
    }

    // Actions

    private boolean save() {
        String text = area.getText();
        // Like nano, end the file with a new line.
        if (!text.isEmpty() && !text.endsWith("\n")) text += "\n";
        try {
            files.write(path, text);
        } catch (FileException e) {
            message.setText("[ This file cannot be saved here ]");
            return false;
        }
        setModified(false);
        long lines = text.lines().count();
        message.setText("[ Saved " + lines + (lines == 1 ? " line ]" : " lines ]"));
        return true;
    }

    private void exit() {
        if (!modified) {
            onClose.run();
            return;
        }
        asking = true;
        area.setEditable(false);
        message.setText("Save the changes?");
        showKeys(key("Y", "Yes", () -> answer(true)), key("N", "No", () -> answer(false)), key("Esc", "Cancel", this::cancel));
    }

    private void answer(boolean save) {
        if (!save || save()) onClose.run();
        else cancel();
    }

    private void cancel() {
        if (!asking) return;
        asking = false;
        area.setEditable(true);
        message.setText(" ");
        showEditKeys();
        focus();
    }

    private void setModified(boolean value) {
        modified = value;
        state.setText(value ? "Modified" : "");
        if (value) message.setText(" ");
    }

    private void on(int key, int modifiers, Runnable action) {
        KeyStroke stroke = KeyStroke.getKeyStroke(key, modifiers);
        area.getInputMap().put(stroke, stroke.toString());
        area.getActionMap().put(stroke.toString(), new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                action.run();
            }
        });
    }
}
