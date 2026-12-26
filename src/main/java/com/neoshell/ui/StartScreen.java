package com.neoshell.ui;

import com.neoshell.shell.OSType;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;

/** The first window. Each card is a small picture of the terminal it opens. */
public class StartScreen extends JFrame {

    private static final Color BACKGROUND = new Color(0x16181D);
    private static final Color TEXT = new Color(0xF1F1EE);
    private static final Color MUTED = new Color(0xA3A8B0);

    public StartScreen() {
        super("NeoShell");
        JPanel root = new JPanel(new BorderLayout(0, 26));
        root.setBackground(BACKGROUND);
        root.setBorder(BorderFactory.createEmptyBorder(34, 36, 30, 36));
        root.add(heading(), BorderLayout.NORTH);
        root.add(cards(), BorderLayout.CENTER);
        root.add(label("Every command is simulated. Your real files are safe.", 13, Font.PLAIN, MUTED), BorderLayout.SOUTH);

        setContentPane(root);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setResizable(false);
        pack();
        setLocationRelativeTo(null);
    }

    private JPanel heading() {
        JPanel heading = new JPanel();
        heading.setOpaque(false);
        heading.setLayout(new BoxLayout(heading, BoxLayout.Y_AXIS));
        heading.add(label("NeoShell", 30, Font.BOLD, TEXT));
        heading.add(Box.createVerticalStrut(6));
        heading.add(label("Which terminal do you want to practice?", 16, Font.PLAIN, MUTED));
        return heading;
    }

    private JPanel cards() {
        JPanel cards = new JPanel(new GridLayout(1, 3, 18, 0));
        cards.setOpaque(false);
        for (OSType os : OSType.values()) {
            Card card = new Card(os);
            card.addActionListener(e -> {
                dispose();
                new TerminalWindow(os).setVisible(true);
            });
            cards.add(card);
        }
        return cards;
    }

    private static JLabel label(String text, int size, int style, Color color) {
        JLabel label = new JLabel(text);
        label.setFont(new Font(Font.SANS_SERIF, style, size));
        label.setForeground(color);
        return label;
    }

    /** A button that looks like a tiny terminal window. */
    private static class Card extends JButton {
        private static final int BAR = 26;

        private final OSType os;
        private final Theme theme;

        Card(OSType os) {
            super(os.label);
            this.os = os;
            this.theme = Theme.of(os);
            setPreferredSize(new Dimension(236, 190));
            setContentAreaFilled(false);
            setBorder(null);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            getAccessibleContext().setAccessibleName("Open the " + os.label + " terminal");
            // Enter opens the card too, not only the space bar.
            getInputMap().put(KeyStroke.getKeyStroke("ENTER"), "pressed");
            getInputMap().put(KeyStroke.getKeyStroke("released ENTER"), "released");
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int screenBottom = getHeight() - 52;
            g.setColor(theme.background());
            g.fillRect(0, 0, getWidth(), screenBottom);
            g.setColor(new Color(0x3A3D45));
            g.fillRect(0, 0, getWidth(), BAR);
            paintWindowButtons(g);
            paintLines(g);

            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 17));
            g.setColor(TEXT);
            g.drawString(os.label, 2, screenBottom + 26);
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
            g.setColor(MUTED);
            g.drawString(os.shell, 2, screenBottom + 45);

            boolean active = getModel().isRollover() || isFocusOwner();
            g.setColor(active ? theme.accent() : new Color(0x3A3D45));
            g.setStroke(new BasicStroke(2));
            g.drawRect(1, 1, getWidth() - 2, screenBottom - 2);
            g.dispose();
        }

        private void paintWindowButtons(Graphics2D g) {
            if (os == OSType.MAC) {
                Color[] colors = {new Color(0xFF5F57), new Color(0xFEBC2E), new Color(0x28C840)};
                for (int i = 0; i < 3; i++) {
                    g.setColor(colors[i]);
                    g.fillOval(12 + i * 16, 8, 10, 10);
                }
                return;
            }
            int right = getWidth() - 20;
            g.setColor(new Color(0xD8D8D8));
            g.setStroke(new BasicStroke(1.2f));
            g.drawLine(right, 9, right + 8, 17);
            g.drawLine(right, 17, right + 8, 9);
            g.drawRect(right - 24, 9, 8, 8);
            g.drawLine(right - 48, 13, right - 40, 13);
        }

        private void paintLines(Graphics2D g) {
            g.setFont(theme.font().deriveFont(12f));
            int x = 12;
            int y = BAR + 24;
            switch (os) {
                case WINDOWS -> {
                    write(g, "C:\\Users\\Student>dir", theme.text(), x, y);
                    write(g, "<DIR>  Desktop", theme.text(), x, y + 20);
                    write(g, "<DIR>  Documents", theme.text(), x, y + 38);
                    write(g, "       notes.txt", theme.text(), x, y + 56);
                }
                case MAC -> {
                    write(g, "student@mac ~ % ls", theme.text(), x, y);
                    write(g, "Desktop     notes.txt", theme.text(), x, y + 20);
                    write(g, "Documents   readme.txt", theme.text(), x, y + 38);
                    write(g, "student@mac ~ % _", theme.text(), x, y + 58);
                }
                case LINUX -> {
                    int next = write(g, "student@neoshell", theme.user(), x, y);
                    next = write(g, ":", theme.text(), next, y);
                    next = write(g, "~", theme.folder(), next, y);
                    write(g, "$ ls", theme.text(), next, y);
                    next = write(g, "Desktop     ", theme.folder(), x, y + 20);
                    write(g, "notes.txt", theme.text(), next, y + 20);
                    next = write(g, "Documents   ", theme.folder(), x, y + 38);
                    write(g, "readme.txt", theme.text(), next, y + 38);
                }
            }
        }

        private int write(Graphics2D g, String text, Color color, int x, int y) {
            g.setColor(color);
            g.drawString(text, x, y);
            return x + g.getFontMetrics().stringWidth(text);
        }
    }
}
