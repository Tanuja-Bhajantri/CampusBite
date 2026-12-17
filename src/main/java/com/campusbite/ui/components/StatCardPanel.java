package com.campusbite.ui.components;

import com.campusbite.ui.ThemeManager;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;

/**
 * Reusable KPI metric card for dashboards and token boards.
 */
public class StatCardPanel extends JPanel {

    private final JLabel valueLabel;
    private final JLabel subtitleLabel;

    public StatCardPanel(String title, String initialValue, String subtitle, Color accentColor) {
        setLayout(new BorderLayout(0, 6));
        setBackground(ThemeManager.CARD_BG);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 4, 0, 0, accentColor),
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(ThemeManager.CARD_BORDER, 1),
                        BorderFactory.createEmptyBorder(12, 14, 12, 14)
                )
        ));

        JPanel content = new JPanel();
        content.setOpaque(false);
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));

        JLabel titleLabel = new JLabel(title.toUpperCase());
        titleLabel.setFont(ThemeManager.FONT_SMALL);
        titleLabel.setForeground(ThemeManager.TEXT_MUTED);

        valueLabel = new JLabel(initialValue);
        valueLabel.setFont(new Font("Segoe UI", Font.BOLD, 24));
        valueLabel.setForeground(ThemeManager.TEXT_DARK);

        subtitleLabel = new JLabel(subtitle);
        subtitleLabel.setFont(ThemeManager.FONT_SMALL);
        subtitleLabel.setForeground(accentColor);

        content.add(titleLabel);
        content.add(valueLabel);
        content.add(subtitleLabel);
        add(content, BorderLayout.CENTER);
    }

    public void updateMetric(String value, String subtitle) {
        valueLabel.setText(value);
        if (subtitle != null) {
            subtitleLabel.setText(subtitle);
        }
    }
}
