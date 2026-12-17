package com.campusbite.ui.components;

import com.campusbite.config.AppConstants;
import com.campusbite.ui.ThemeManager;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Reusable dark-green navigation sidebar for both Student and Admin portals.
 */
public class SidebarNavPanel extends JPanel {

    private final JPanel navItemsContainer;
    private final Map<String, JButton> navButtons = new LinkedHashMap<>();
    private final Consumer<String> onNavigate;
    private String activeKey;

    public SidebarNavPanel(String portalSubtitle, String userName, String userMeta,
                           Consumer<String> onNavigate, Runnable onOopInspector, Runnable onLogout) {
        this.onNavigate = onNavigate;
        setLayout(new BorderLayout());
        setBackground(ThemeManager.SIDEBAR_DARK_GREEN);
        setPreferredSize(new Dimension(235, 0));
        setBorder(BorderFactory.createEmptyBorder(18, 14, 18, 14));

        // Brand Header
        JPanel brandPanel = new JPanel();
        brandPanel.setOpaque(false);
        brandPanel.setLayout(new BoxLayout(brandPanel, BoxLayout.Y_AXIS));

        JLabel logo = new JLabel(AppConstants.APP_NAME);
        logo.setFont(new Font("Segoe UI", Font.BOLD, 24));
        logo.setForeground(Color.WHITE);

        JLabel sub = new JLabel(portalSubtitle);
        sub.setFont(ThemeManager.FONT_SMALL);
        sub.setForeground(ThemeManager.SIDEBAR_MUTED);

        JPanel userCard = new JPanel();
        userCard.setLayout(new BoxLayout(userCard, BoxLayout.Y_AXIS));
        userCard.setBackground(new Color(0x14, 0x35, 0x27));
        userCard.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        userCard.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel nameLbl = new JLabel(userName);
        nameLbl.setFont(ThemeManager.FONT_BODY_BOLD);
        nameLbl.setForeground(Color.WHITE);
        JLabel metaLbl = new JLabel(userMeta);
        metaLbl.setFont(ThemeManager.FONT_SMALL);
        metaLbl.setForeground(ThemeManager.SIDEBAR_MUTED);

        userCard.add(nameLbl);
        userCard.add(Box.createVerticalStrut(2));
        userCard.add(metaLbl);

        brandPanel.add(logo);
        brandPanel.add(sub);
        brandPanel.add(Box.createVerticalStrut(14));
        brandPanel.add(userCard);
        brandPanel.add(Box.createVerticalStrut(18));

        // Nav Buttons Container
        navItemsContainer = new JPanel();
        navItemsContainer.setOpaque(false);
        navItemsContainer.setLayout(new BoxLayout(navItemsContainer, BoxLayout.Y_AXIS));

        // Bottom Actions (OOP Inspector + Logout)
        JPanel footerPanel = new JPanel();
        footerPanel.setOpaque(false);
        footerPanel.setLayout(new BoxLayout(footerPanel, BoxLayout.Y_AXIS));

        JButton oopBtn = createFooterButton("OOP Inspector (Lab)");
        oopBtn.addActionListener(e -> onOopInspector.run());

        JButton logoutBtn = createFooterButton("Sign Out");
        logoutBtn.setBackground(new Color(0x7F, 0x1D, 0x1D));
        logoutBtn.addActionListener(e -> onLogout.run());

        footerPanel.add(oopBtn);
        footerPanel.add(Box.createVerticalStrut(8));
        footerPanel.add(logoutBtn);

        add(brandPanel, BorderLayout.NORTH);
        add(navItemsContainer, BorderLayout.CENTER);
        add(footerPanel, BorderLayout.SOUTH);
    }

    public void addNavItem(String key, String label) {
        JButton btn = new JButton(label);
        btn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        btn.setPreferredSize(new Dimension(200, 40));
        btn.setHorizontalAlignment(SwingConstants.LEFT);
        btn.setFont(ThemeManager.FONT_BODY_BOLD);
        btn.setForeground(ThemeManager.SIDEBAR_TEXT);
        btn.setBackground(ThemeManager.SIDEBAR_DARK_GREEN);
        btn.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.addActionListener(e -> {
            setActiveItem(key);
            onNavigate.accept(key);
        });
        navButtons.put(key, btn);
        navItemsContainer.add(btn);
        navItemsContainer.add(Box.createVerticalStrut(6));
    }

    public void setActiveItem(String key) {
        this.activeKey = key;
        for (Map.Entry<String, JButton> entry : navButtons.entrySet()) {
            boolean selected = entry.getKey().equals(key);
            JButton b = entry.getValue();
            b.setBackground(selected ? ThemeManager.SIDEBAR_ACTIVE_GREEN : ThemeManager.SIDEBAR_DARK_GREEN);
            b.setBorder(selected
                    ? BorderFactory.createCompoundBorder(
                            BorderFactory.createMatteBorder(0, 4, 0, 0, ThemeManager.PRIMARY_ORANGE),
                            BorderFactory.createEmptyBorder(8, 8, 8, 12))
                    : BorderFactory.createEmptyBorder(8, 12, 8, 12));
        }
    }

    public void updateItemText(String key, String updatedLabel) {
        JButton btn = navButtons.get(key);
        if (btn != null) {
            btn.setText(updatedLabel);
        }
    }

    public String getActiveKey() {
        return activeKey;
    }

    private JButton createFooterButton(String label) {
        JButton btn = new JButton(label);
        btn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        btn.setFont(ThemeManager.FONT_BODY_BOLD);
        btn.setForeground(Color.WHITE);
        btn.setBackground(new Color(0x23, 0x53, 0x3F));
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }
}
