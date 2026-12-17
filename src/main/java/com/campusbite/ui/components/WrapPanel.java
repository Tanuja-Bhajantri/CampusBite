package com.campusbite.ui.components;

import javax.swing.JPanel;
import javax.swing.Scrollable;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Insets;
import java.awt.Rectangle;

/**
 * Scrollable wrapping flow container so food and token cards reflow responsively on window resize.
 */
public class WrapPanel extends JPanel implements Scrollable {

    public WrapPanel(int hgap, int vgap) {
        setLayout(new WrapLayout(FlowLayout.LEFT, hgap, vgap));
        setOpaque(false);
    }

    @Override
    public Dimension getPreferredScrollableViewportSize() {
        return getPreferredSize();
    }

    @Override
    public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
        return 24;
    }

    @Override
    public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
        return 120;
    }

    @Override
    public boolean getScrollableTracksViewportWidth() {
        return true;
    }

    @Override
    public boolean getScrollableTracksViewportHeight() {
        return false;
    }

    private static final class WrapLayout extends FlowLayout {

        private WrapLayout(int align, int hgap, int vgap) {
            super(align, hgap, vgap);
        }

        @Override
        public Dimension preferredLayoutSize(Container target) {
            return layoutSize(target, true);
        }

        @Override
        public Dimension minimumLayoutSize(Container target) {
            Dimension min = layoutSize(target, false);
            min.width -= (getHgap() + 1);
            return min;
        }

        private Dimension layoutSize(Container target, boolean preferred) {
            synchronized (target.getTreeLock()) {
                int targetWidth = 0;
                Container p = target.getParent();
                while (p != null) {
                    if (p.getWidth() > 0) {
                        Insets pInsets = p.getInsets();
                        targetWidth = p.getWidth() - (pInsets.left + pInsets.right);
                        if (p != target.getParent() && target.getParent() != null) {
                            Insets parentInsets = target.getParent().getInsets();
                            targetWidth -= (parentInsets.left + parentInsets.right);
                        }
                        break;
                    }
                    p = p.getParent();
                }
                if (targetWidth <= 0) {
                    targetWidth = target.getSize().width > 0 ? target.getSize().width : 800;
                }
                Insets insets = target.getInsets();
                int maxWidth = targetWidth - (insets.left + insets.right + getHgap() * 2);
                Dimension dim = new Dimension(0, 0);
                int rowWidth = 0;
                int rowHeight = 0;

                for (int i = 0; i < target.getComponentCount(); i++) {
                    Component m = target.getComponent(i);
                    if (m.isVisible()) {
                        Dimension d = preferred ? m.getPreferredSize() : m.getMinimumSize();
                        if (rowWidth + d.width > maxWidth && rowWidth > 0) {
                            dim.width = Math.max(dim.width, rowWidth);
                            dim.height += rowHeight + getVgap();
                            rowWidth = 0;
                            rowHeight = 0;
                        }
                        if (rowWidth != 0) {
                            rowWidth += getHgap();
                        }
                        rowWidth += d.width;
                        rowHeight = Math.max(rowHeight, d.height);
                    }
                }
                dim.width = Math.max(dim.width, rowWidth) + insets.left + insets.right + getHgap() * 2;
                dim.height += rowHeight + insets.top + insets.bottom + getVgap() * 2;
                return dim;
            }
        }
    }
}
