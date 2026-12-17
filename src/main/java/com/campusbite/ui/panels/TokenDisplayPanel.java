package com.campusbite.ui.panels;

import com.campusbite.exception.DatabaseOperationException;
import com.campusbite.model.Token;
import com.campusbite.model.enums.TokenStatus;
import com.campusbite.service.TokenService;
import com.campusbite.ui.ThemeManager;
import com.campusbite.ui.components.StatusBadgeLabel;
import com.campusbite.ui.components.WrapPanel;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.util.List;

/**
 * Live Token Display screen showing READY FOR PICKUP and PREPARING / WAITING tokens.
 * Updated safely via Swing EDT from {@link com.campusbite.thread.TokenBoardPoller}.
 */
public class TokenDisplayPanel extends JPanel {

    private final TokenService tokenService;
    private final WrapPanel readyPanel = new WrapPanel(12, 12);
    private final WrapPanel preparingPanel = new WrapPanel(12, 12);
    private final JLabel statusInfoLbl = new JLabel("Live token polling active");

    public TokenDisplayPanel(TokenService tokenService) {
        this.tokenService = tokenService;
        buildUI();
        refreshFromDb();
    }

    private void buildUI() {
        setLayout(new BorderLayout(0, 12));
        setOpaque(false);

        JPanel topBar = ThemeManager.createCardPanel();
        topBar.setLayout(new BorderLayout());
        JLabel title = ThemeManager.createSectionHeader("Live Campus Canteen Token Board");
        statusInfoLbl.setFont(ThemeManager.FONT_SMALL);
        statusInfoLbl.setForeground(ThemeManager.VEG_GREEN);

        JPanel right = new JPanel();
        right.setOpaque(false);
        JButton refreshBtn = ThemeManager.createPrimaryButton("Refresh Tokens");
        refreshBtn.addActionListener(e -> refreshFromDb());
        right.add(statusInfoLbl);
        right.add(refreshBtn);

        topBar.add(title, BorderLayout.WEST);
        topBar.add(right, BorderLayout.EAST);

        JPanel boards = new JPanel(new GridLayout(2, 1, 0, 14));
        boards.setOpaque(false);

        boards.add(createSection("READY FOR PICKUP (Proceed to Counter)", readyPanel, ThemeManager.VEG_GREEN));
        boards.add(createSection("NOW PREPARING / WAITING IN QUEUE", preparingPanel, ThemeManager.PRIMARY_ORANGE));

        add(topBar, BorderLayout.NORTH);
        add(boards, BorderLayout.CENTER);
    }

    private JPanel createSection(String title, WrapPanel container, Color accent) {
        JPanel section = ThemeManager.createCardPanel();
        section.setLayout(new BorderLayout(0, 8));
        JLabel hdr = new JLabel(title);
        hdr.setFont(ThemeManager.FONT_SUBTITLE);
        hdr.setForeground(accent);
        section.add(hdr, BorderLayout.NORTH);

        JScrollPane scroll = new JScrollPane(container);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(ThemeManager.CARD_BG);
        section.add(scroll, BorderLayout.CENTER);
        return section;
    }

    public void refreshFromDb() {
        try {
            updateTokens(tokenService.getActiveTokens());
        } catch (DatabaseOperationException ignored) {
        }
    }

    public void updateTokensOnEdt(List<Token> tokens) {
        SwingUtilities.invokeLater(() -> updateTokens(tokens));
    }

    private void updateTokens(List<Token> tokens) {
        readyPanel.removeAll();
        preparingPanel.removeAll();

        int readyCount = 0;
        int prepCount = 0;
        for (Token t : tokens) {
            JPanel card = createTokenCard(t);
            if (t.getStatus() == TokenStatus.READY_FOR_PICKUP) {
                readyPanel.add(card);
                readyCount++;
            } else {
                preparingPanel.add(card);
                prepCount++;
            }
        }

        if (readyCount == 0) {
            readyPanel.add(new JLabel("No tokens ready for pickup yet."));
        }
        if (prepCount == 0) {
            preparingPanel.add(new JLabel("No orders currently waiting in queue."));
        }

        readyPanel.revalidate();
        readyPanel.repaint();
        preparingPanel.revalidate();
        preparingPanel.repaint();
    }

    private JPanel createTokenCard(Token token) {
        JPanel card = new JPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setPreferredSize(new Dimension(215, 96));
        boolean isReady = token.getStatus() == TokenStatus.READY_FOR_PICKUP;
        card.setBackground(isReady ? new Color(0xEC, 0xFD, 0xF5) : ThemeManager.SOFT_ORANGE_BG);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(isReady ? ThemeManager.VEG_GREEN : ThemeManager.PRIMARY_ORANGE, 2, true),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)
        ));

        JLabel codeLbl = new JLabel(token.getTokenCode());
        codeLbl.setFont(ThemeManager.FONT_TOKEN_BIG);
        codeLbl.setForeground(ThemeManager.TEXT_DARK);

        JLabel orderLbl = new JLabel("Order #" + token.getOrderId());
        orderLbl.setFont(ThemeManager.FONT_SMALL);
        orderLbl.setForeground(ThemeManager.TEXT_MUTED);

        card.add(codeLbl);
        card.add(orderLbl);
        card.add(StatusBadgeLabel.forTokenStatus(token.getStatus()));
        return card;
    }
}
