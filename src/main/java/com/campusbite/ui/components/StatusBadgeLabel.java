package com.campusbite.ui.components;

import com.campusbite.model.enums.OrderStatus;
import com.campusbite.model.enums.TokenStatus;
import com.campusbite.ui.ThemeManager;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import java.awt.Color;

/**
 * Reusable colored status pill label for {@link OrderStatus} and {@link TokenStatus}.
 */
public class StatusBadgeLabel extends JLabel {

    public StatusBadgeLabel(String text, Color background, Color foreground) {
        super(text, CENTER);
        setOpaque(true);
        setBackground(background);
        setForeground(foreground);
        setFont(ThemeManager.FONT_SMALL);
        setBorder(BorderFactory.createEmptyBorder(3, 10, 3, 10));
    }

    public static StatusBadgeLabel forOrderStatus(OrderStatus status) {
        return switch (status) {
            case PLACED -> new StatusBadgeLabel("PLACED", new Color(0xDB, 0xEA, 0xFE), ThemeManager.INFO_BLUE);
            case PREPARING -> new StatusBadgeLabel("PREPARING", ThemeManager.SOFT_ORANGE_BG, ThemeManager.PRIMARY_ORANGE);
            case READY -> new StatusBadgeLabel("READY FOR PICKUP", new Color(0xCC, 0xFB, 0xF1), ThemeManager.READY_TEAL);
            case COMPLETED -> new StatusBadgeLabel("COMPLETED", new Color(0xDC, 0xFC, 0xE7), ThemeManager.VEG_GREEN);
            case CANCELLED -> new StatusBadgeLabel("CANCELLED", new Color(0xFE, 0xE2, 0xE2), ThemeManager.NON_VEG_RED);
        };
    }

    public static StatusBadgeLabel forTokenStatus(TokenStatus status) {
        return switch (status) {
            case WAITING -> new StatusBadgeLabel("WAITING", new Color(0xDB, 0xEA, 0xFE), ThemeManager.INFO_BLUE);
            case IN_PROGRESS -> new StatusBadgeLabel("PREPARING", ThemeManager.SOFT_ORANGE_BG, ThemeManager.PRIMARY_ORANGE);
            case READY_FOR_PICKUP -> new StatusBadgeLabel("READY NOW", new Color(0xDC, 0xFC, 0xE7), ThemeManager.VEG_GREEN);
            case COLLECTED -> new StatusBadgeLabel("COLLECTED", new Color(0xE5, 0xE7, 0xEB), ThemeManager.TEXT_DARK);
            case EXPIRED -> new StatusBadgeLabel("CANCELLED", new Color(0xFE, 0xE2, 0xE2), ThemeManager.NON_VEG_RED);
        };
    }
}
