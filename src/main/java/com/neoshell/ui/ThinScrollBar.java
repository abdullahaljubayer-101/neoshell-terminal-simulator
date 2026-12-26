package com.neoshell.ui;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JScrollPane;
import javax.swing.plaf.basic.BasicScrollBarUI;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Rectangle;

/** A quiet scroll bar without arrow buttons. */
class ThinScrollBar extends BasicScrollBarUI {

    static JScrollPane wrap(Component view, Color background) {
        JScrollPane pane = new JScrollPane(view, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        pane.setBorder(null);
        pane.getViewport().setBackground(background);
        pane.getVerticalScrollBar().setUI(new ThinScrollBar());
        pane.getVerticalScrollBar().setPreferredSize(new Dimension(10, 0));
        pane.getVerticalScrollBar().setBackground(background);
        pane.getVerticalScrollBar().setUnitIncrement(18);
        return pane;
    }

    @Override
    protected void paintTrack(Graphics g, JComponent bar, Rectangle area) {
        g.setColor(bar.getBackground());
        g.fillRect(area.x, area.y, area.width, area.height);
    }

    @Override
    protected void paintThumb(Graphics g, JComponent bar, Rectangle area) {
        g.setColor(new Color(255, 255, 255, 70));
        g.fillRect(area.x + 2, area.y + 2, area.width - 4, area.height - 4);
    }

    @Override
    protected JButton createDecreaseButton(int orientation) {
        return noButton();
    }

    @Override
    protected JButton createIncreaseButton(int orientation) {
        return noButton();
    }

    private JButton noButton() {
        JButton button = new JButton();
        button.setPreferredSize(new Dimension(0, 0));
        return button;
    }
}
