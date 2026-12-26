package com.neoshell.ui;

import com.neoshell.shell.OSType;

import java.awt.Color;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.util.List;

/** The colors and font of one terminal. */
record Theme(Color background, Color text, Color user, Color folder, Color error, Color accent, Font font) {

    static Theme of(OSType os) {
        return switch (os) {
            case WINDOWS -> new Theme(new Color(0x0C0C0C), new Color(0xCCCCCC), new Color(0xCCCCCC),
                    new Color(0xCCCCCC), new Color(0xF2707A), new Color(0x4CA6FF),
                    font("Cascadia Mono", "Consolas"));
            case MAC -> new Theme(new Color(0x1E1E1E), new Color(0xF2F2F2), new Color(0xF2F2F2),
                    new Color(0xF2F2F2), new Color(0xFF8272), new Color(0xD0D0D0),
                    font("Menlo", "Monaco"));
            case LINUX -> new Theme(new Color(0x300A24), new Color(0xEEEEEC), new Color(0x8AE234),
                    new Color(0x8FB4E8), new Color(0xFF7F7F), new Color(0xF08A5D),
                    font("Ubuntu Mono", "DejaVu Sans Mono"));
        };
    }

    /** The first font that this computer has. */
    private static Font font(String... names) {
        List<String> installed = List.of(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames());
        for (String name : names)
            if (installed.contains(name)) return new Font(name, Font.PLAIN, 14);
        return new Font(Font.MONOSPACED, Font.PLAIN, 14);
    }
}
