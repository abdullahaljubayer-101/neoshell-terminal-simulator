package com.neoshell;

import com.neoshell.ui.StartScreen;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;

public class Main {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            // The same plain look everywhere, because NeoShell draws its own colors.
            try {
                UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
            } catch (Exception e) {
                System.err.println("Using the default look: " + e.getMessage());
            }
            new StartScreen().setVisible(true);
        });
    }
}
