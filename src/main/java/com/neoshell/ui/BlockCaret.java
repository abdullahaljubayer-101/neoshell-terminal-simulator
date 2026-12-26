package com.neoshell.ui;

import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultCaret;
import javax.swing.text.JTextComponent;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Rectangle;

/** The block cursor of a terminal. The letter under it stays readable. */
class BlockCaret extends DefaultCaret {

    BlockCaret() {
        setBlinkRate(550);
    }

    @Override
    protected synchronized void damage(Rectangle area) {
        if (area == null) return;
        x = area.x;
        y = area.y;
        width = blockWidth();
        height = area.height;
        repaint();
    }

    @Override
    public void paint(Graphics g) {
        JTextComponent text = getComponent();
        if (text == null || !isVisible()) return;
        try {
            Rectangle area = text.modelToView2D(getDot()).getBounds();
            // The first paint after a move has the old size, so set it again.
            if (x != area.x || y != area.y || width != blockWidth()) damage(area);
            Color color = text.getCaretColor();
            g.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), 150));
            g.fillRect(area.x, area.y, blockWidth(), area.height);
        } catch (BadLocationException e) {
            // The text changed while it was painted. The next paint is right again.
        }
    }

    private int blockWidth() {
        JTextComponent text = getComponent();
        return text.getFontMetrics(text.getFont()).charWidth('m');
    }
}
