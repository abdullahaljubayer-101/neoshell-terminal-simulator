package com.neoshell.ui;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JTextPane;
import javax.swing.KeyStroke;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import java.awt.Color;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.io.IOException;

/** A text area where only the line after the last prompt can be changed, like in a terminal. */
class TerminalPane extends JTextPane {

    /** What the window does with the keys. */
    interface Listener {
        void enter(String line);
        String previous();
        String next();
        String complete(String line);
        void cancel();
        void clear();
    }

    private final Theme theme;
    private final Listener listener;
    private int inputStart;
    private boolean printing;

    TerminalPane(Theme theme, Listener listener) {
        this.theme = theme;
        this.listener = listener;

        setBackground(theme.background());
        setForeground(theme.text());
        setCaretColor(theme.text());
        setSelectionColor(new Color(0x4D6A91));
        setSelectedTextColor(Color.WHITE);
        setFont(theme.font());
        setCaret(new BlockCaret());
        setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        setFocusTraversalKeysEnabled(false); // so that Tab completes names

        ((AbstractDocument) getDocument()).setDocumentFilter(new InputGuard());
        addKeys();
    }

    // Printing

    void print(String text, Color color, boolean bold) {
        SimpleAttributeSet style = style(color);
        StyleConstants.setBold(style, bold);
        printing = true;
        try {
            getDocument().insertString(getDocument().getLength(), text, style);
        } catch (BadLocationException e) {
            throw new IllegalStateException(e);
        } finally {
            printing = false;
        }
        inputStart = getDocument().getLength();
        setCaretPosition(inputStart);
    }

    void clearScreen() {
        printing = true;
        setText("");
        printing = false;
        inputStart = 0;
    }

    boolean atLineStart() {
        try {
            int length = getDocument().getLength();
            return length == 0 || getDocument().getText(length - 1, 1).equals("\n");
        } catch (BadLocationException e) {
            throw new IllegalStateException(e);
        }
    }

    // The line that is being typed

    String input() {
        try {
            return getDocument().getText(inputStart, getDocument().getLength() - inputStart);
        } catch (BadLocationException e) {
            throw new IllegalStateException(e);
        }
    }

    private void setInput(String line) {
        try {
            ((AbstractDocument) getDocument()).replace(inputStart, getDocument().getLength() - inputStart, line, null);
        } catch (BadLocationException e) {
            throw new IllegalStateException(e);
        }
        setCaretPosition(getDocument().getLength());
    }

    /** Every full line of the pasted text runs, like in a real terminal. */
    @Override
    public void paste() {
        String text;
        try {
            text = (String) Toolkit.getDefaultToolkit().getSystemClipboard().getData(DataFlavor.stringFlavor);
        } catch (UnsupportedFlavorException | IOException | IllegalStateException e) {
            return; // nothing useful to paste
        }
        String[] lines = text.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            if (getCaretPosition() < inputStart) setCaretPosition(getDocument().getLength());
            replaceSelection(lines[i]);
            if (i < lines.length - 1 && isEditable() && isShowing()) submit();
        }
    }

    /** Only the typed text can be cut. */
    @Override
    public void cut() {
        if (getSelectionStart() >= inputStart) super.cut();
        else copy();
    }

    private void submit() {
        String line = input();
        print("\n", theme.text(), false);
        listener.enter(line);
    }

    // Keys

    private void addKeys() {
        int menuKey = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        int control = InputEvent.CTRL_DOWN_MASK;

        on(KeyEvent.VK_ENTER, 0, this::submit);
        on(KeyEvent.VK_UP, 0, () -> setInput(listener.previous()));
        on(KeyEvent.VK_DOWN, 0, () -> setInput(listener.next()));
        on(KeyEvent.VK_TAB, 0, () -> setInput(listener.complete(input())));
        on(KeyEvent.VK_HOME, 0, () -> setCaretPosition(inputStart));
        on(KeyEvent.VK_LEFT, 0, () -> {
            int position = getSelectionStart() < getSelectionEnd() ? getSelectionStart() : getCaretPosition() - 1;
            setCaretPosition(Math.max(inputStart, position));
        });

        on(KeyEvent.VK_L, control, listener::clear);
        on(KeyEvent.VK_U, control, () -> setInput(""));
        on(KeyEvent.VK_C, control, () -> {
            if (menuKey == control && getSelectionStart() < getSelectionEnd()) copy();
            else listener.cancel();
        });
        on(KeyEvent.VK_V, menuKey, this::paste);
        on(KeyEvent.VK_X, menuKey, this::cut);
        on(KeyEvent.VK_A, menuKey, this::selectAll);
        if (menuKey != control) on(KeyEvent.VK_C, menuKey, this::copy);
        on(KeyEvent.VK_C, control | InputEvent.SHIFT_DOWN_MASK, this::copy);
        on(KeyEvent.VK_V, control | InputEvent.SHIFT_DOWN_MASK, this::paste);
    }

    private void on(int key, int modifiers, Runnable action) {
        KeyStroke stroke = KeyStroke.getKeyStroke(key, modifiers);
        getInputMap().put(stroke, stroke.toString());
        getActionMap().put(stroke.toString(), new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                action.run();
            }
        });
    }

    private SimpleAttributeSet style(Color color) {
        SimpleAttributeSet style = new SimpleAttributeSet();
        StyleConstants.setForeground(style, color);
        StyleConstants.setFontFamily(style, theme.font().getFamily());
        StyleConstants.setFontSize(style, theme.font().getSize());
        return style;
    }

    /** Keeps everything before the prompt as it is. Typing there goes to the end of the line instead. */
    private class InputGuard extends DocumentFilter {
        @Override
        public void insertString(FilterBypass bypass, int offset, String text, AttributeSet style) throws BadLocationException {
            if (printing) super.insertString(bypass, offset, text, style);
            else replace(bypass, offset, 0, text, style);
        }

        @Override
        public void remove(FilterBypass bypass, int offset, int length) throws BadLocationException {
            int start = printing ? offset : Math.max(offset, inputStart);
            int end = offset + length;
            if (end > start) super.remove(bypass, start, end - start);
        }

        @Override
        public void replace(FilterBypass bypass, int offset, int length, String text, AttributeSet style) throws BadLocationException {
            if (printing) {
                super.replace(bypass, offset, length, text, style);
                return;
            }
            boolean locked = offset < inputStart;
            int start = locked ? bypass.getDocument().getLength() : offset;
            super.replace(bypass, start, locked ? 0 : length, text, style(theme.text()));
            if (locked) setCaretPosition(bypass.getDocument().getLength());
        }
    }
}
