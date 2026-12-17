package com.campusbite.ui;

import com.formdev.flatlaf.FlatLightLaf;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.UIManager;
import javax.swing.border.Border;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;

/**
 * Central FlatLaf + Swing theme palette and reusable styling helpers for CampusBite.
 * Palette: Dark Green navigation sidebar, warm Cream background, Orange primary CTAs.
 */
public final class ThemeManager {

    // Brand Colors
    public static final Color SIDEBAR_DARK_GREEN = new Color(0x1B, 0x43, 0x32);
    public static final Color SIDEBAR_ACTIVE_GREEN = new Color(0x2D, 0x6A, 0x4F);
    public static final Color SIDEBAR_TEXT = new Color(0xEC, 0xFD, 0xF5);
    public static final Color SIDEBAR_MUTED = new Color(0xB7, 0xE4, 0xC7);

    public static final Color CREAM_BG = new Color(0xFA, 0xF7, 0xF2);
    public static final Color CARD_BG = Color.WHITE;
    public static final Color CARD_BORDER = new Color(0xE5, 0xDF, 0xD5);

    public static final Color PRIMARY_ORANGE = new Color(0xE6, 0x51, 0x00);
    public static final Color PRIMARY_ORANGE_HOVER = new Color(0xF5, 0x7C, 0x00);
    public static final Color SOFT_ORANGE_BG = new Color(0xFF, 0xF3, 0xE0);

    public static final Color TEXT_DARK = new Color(0x1F, 0x29, 0x37);
    public static final Color TEXT_MUTED = new Color(0x6B, 0x72, 0x80);

    public static final Color VEG_GREEN = new Color(0x15, 0x80, 0x3D);
    public static final Color NON_VEG_RED = new Color(0xB9, 0x1C, 0x1C);
    public static final Color INFO_BLUE = new Color(0x1D, 0x4E, 0xD8);
    public static final Color READY_TEAL = new Color(0x0F, 0x76, 0x6E);
    public static final Color WARNING_AMBER = new Color(0xD9, 0x77, 0x06);

    // Typography
    public static final Font FONT_TITLE = new Font("Segoe UI", Font.BOLD, 22);
    public static final Font FONT_SUBTITLE = new Font("Segoe UI", Font.BOLD, 16);
    public static final Font FONT_BODY = new Font("Segoe UI", Font.PLAIN, 13);
    public static final Font FONT_BODY_BOLD = new Font("Segoe UI", Font.BOLD, 13);
    public static final Font FONT_SMALL = new Font("Segoe UI", Font.PLAIN, 12);
    public static final Font FONT_MONO = new Font("Consolas", Font.PLAIN, 13);
    public static final Font FONT_TOKEN_BIG = new Font("Consolas", Font.BOLD, 22);

    private ThemeManager() {
    }

    public static void applyGlobalTheme() {
        try {
            FlatLightLaf.setup();
            UIManager.put("defaultFont", FONT_BODY);
            UIManager.put("Panel.background", CREAM_BG);
            UIManager.put("Button.arc", 10);
            UIManager.put("Component.arc", 10);
            UIManager.put("TextComponent.arc", 8);
            UIManager.put("Component.focusWidth", 1);
            UIManager.put("Component.focusColor", PRIMARY_ORANGE);
            UIManager.put("Table.rowHeight", 32);
            UIManager.put("Table.showHorizontalLines", true);
            UIManager.put("Table.gridColor", CARD_BORDER);
            UIManager.put("TableHeader.font", FONT_BODY_BOLD);
            UIManager.put("TableHeader.background", new Color(0xF3, 0xEE, 0xE6));
            UIManager.put("ScrollBar.width", 10);
        } catch (Exception ignored) {
            // Fall back safely to default Swing L&F if headless or unavailable
        }
    }

    public static JButton createPrimaryButton(String text) {
        JButton btn = new JButton(text);
        btn.setBackground(PRIMARY_ORANGE);
        btn.setForeground(Color.WHITE);
        btn.setFont(FONT_BODY_BOLD);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.putClientProperty("JButton.buttonType", "roundRect");
        return btn;
    }

    public static JButton createSecondaryButton(String text) {
        JButton btn = new JButton(text);
        btn.setBackground(Color.WHITE);
        btn.setForeground(SIDEBAR_DARK_GREEN);
        btn.setFont(FONT_BODY_BOLD);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    public static JButton createDangerButton(String text) {
        JButton btn = new JButton(text);
        btn.setBackground(NON_VEG_RED);
        btn.setForeground(Color.WHITE);
        btn.setFont(FONT_BODY_BOLD);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    public static Border createCardBorder() {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(CARD_BORDER, 1, true),
                BorderFactory.createEmptyBorder(14, 16, 14, 16)
        );
    }

    public static JPanel createCardPanel() {
        JPanel panel = new JPanel();
        panel.setBackground(CARD_BG);
        panel.setBorder(createCardBorder());
        return panel;
    }

    public static JLabel createSectionHeader(String title) {
        JLabel label = new JLabel(title);
        label.setFont(FONT_TITLE);
        label.setForeground(SIDEBAR_DARK_GREEN);
        return label;
    }
}
