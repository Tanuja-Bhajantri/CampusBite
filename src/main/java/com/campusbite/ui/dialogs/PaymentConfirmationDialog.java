package com.campusbite.ui.dialogs;

import com.campusbite.config.AppConstants;
import com.campusbite.model.StudentUser;
import com.campusbite.model.enums.PaymentMethod;
import com.campusbite.ui.ThemeManager;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridLayout;

/**
 * Modal payment confirmation screen shown before placing an order.
 * Clearly labels UPI as DEMO PAYMENT (simulated, not connected to a real gateway)
 * and lets the user confirm, simulate a payment failure, or cancel safely.
 */
public class PaymentConfirmationDialog extends JDialog {

    public enum Decision {
        CONFIRMED,
        FAILED,
        CANCELLED
    }

    private final StudentUser student;
    private final PaymentMethod method;
    private final double amount;
    private final int itemCount;
    private Decision decision = Decision.CANCELLED;

    public PaymentConfirmationDialog(Frame owner, StudentUser student,
                                     PaymentMethod method, double amount, int itemCount) {
        super(owner, "Confirm Payment", true);
        this.student = student;
        this.method = method;
        this.amount = amount;
        this.itemCount = itemCount;
        buildUI();
    }

    private void buildUI() {
        setSize(490, method == PaymentMethod.UPI ? 390 : 350);
        setLocationRelativeTo(getOwner());
        setLayout(new BorderLayout(0, 12));
        getContentPane().setBackground(ThemeManager.CREAM_BG);

        // Header
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(ThemeManager.SIDEBAR_DARK_GREEN);
        header.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));
        JLabel title = new JLabel("Payment Confirmation");
        title.setFont(ThemeManager.FONT_SUBTITLE);
        title.setForeground(Color.WHITE);
        header.add(title, BorderLayout.WEST);

        if (method == PaymentMethod.UPI) {
            JLabel demoBadge = new JLabel("DEMO PAYMENT");
            demoBadge.setOpaque(true);
            demoBadge.setBackground(ThemeManager.PRIMARY_ORANGE);
            demoBadge.setForeground(Color.WHITE);
            demoBadge.setFont(ThemeManager.FONT_SMALL);
            demoBadge.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
            header.add(demoBadge, BorderLayout.EAST);
        }

        // Body
        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setBorder(BorderFactory.createEmptyBorder(8, 20, 8, 20));
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));

        JPanel summaryCard = ThemeManager.createCardPanel();
        summaryCard.setLayout(new GridLayout(3, 2, 8, 8));
        summaryCard.add(new JLabel("Items in Cart:"));
        summaryCard.add(boldValue(String.valueOf(itemCount)));
        summaryCard.add(new JLabel("Payment Method:"));
        summaryCard.add(boldValue(method.getDisplayName()));
        summaryCard.add(new JLabel("Payable Amount:"));
        JLabel amtLbl = boldValue(String.format("%c%.2f", AppConstants.CURRENCY_SYMBOL, amount));
        amtLbl.setForeground(ThemeManager.PRIMARY_ORANGE);
        amtLbl.setFont(ThemeManager.FONT_SUBTITLE);
        summaryCard.add(amtLbl);

        body.add(summaryCard);
        body.add(Box.createVerticalStrut(12));

        JPanel infoCard = ThemeManager.createCardPanel();
        infoCard.setLayout(new BoxLayout(infoCard, BoxLayout.Y_AXIS));

        if (method == PaymentMethod.UPI) {
            JLabel notice = new JLabel("<html><b>DEMO PAYMENT NOTICE:</b> This is a simulated UPI flow for academic demonstration. No real bank or UPI gateway is contacted.</html>");
            notice.setFont(ThemeManager.FONT_SMALL);
            notice.setForeground(ThemeManager.INFO_BLUE);
            infoCard.add(notice);
            infoCard.add(Box.createVerticalStrut(8));

            JPanel upiRow = new JPanel(new BorderLayout(8, 0));
            upiRow.setOpaque(false);
            upiRow.add(new JLabel("Demo UPI ID:"), BorderLayout.WEST);
            JTextField upiIdField = new JTextField("campusbite@demoupi");
            upiIdField.setEditable(false);
            upiRow.add(upiIdField, BorderLayout.CENTER);
            infoCard.add(upiRow);
        } else if (method == PaymentMethod.CAMPUS_WALLET) {
            double balance = student.getWalletBalance();
            double remaining = balance - amount;
            JLabel balLbl = new JLabel(String.format("Current Wallet Balance: %c%.2f",
                    AppConstants.CURRENCY_SYMBOL, balance));
            balLbl.setFont(ThemeManager.FONT_BODY_BOLD);
            JLabel remLbl = new JLabel(String.format("Balance After Order: %c%.2f",
                    AppConstants.CURRENCY_SYMBOL, remaining));
            remLbl.setFont(ThemeManager.FONT_BODY_BOLD);
            remLbl.setForeground(remaining >= 0 ? ThemeManager.VEG_GREEN : ThemeManager.NON_VEG_RED);
            infoCard.add(balLbl);
            infoCard.add(Box.createVerticalStrut(4));
            infoCard.add(remLbl);
        } else {
            JLabel cashLbl = new JLabel("<html><b>Cash Counter Flow:</b> Order &amp; token are created now with Payment Status = <b>PENDING</b>. Pay cash at the counter upon pickup.</html>");
            cashLbl.setFont(ThemeManager.FONT_SMALL);
            cashLbl.setForeground(ThemeManager.TEXT_DARK);
            infoCard.add(cashLbl);
        }

        body.add(infoCard);

        // Footer buttons
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 10));
        footer.setOpaque(false);

        JButton cancelBtn = ThemeManager.createSecondaryButton("Cancel");
        JButton failBtn = ThemeManager.createDangerButton("Simulate Failure");
        String confirmText = switch (method) {
            case UPI -> "Confirm Demo Pay";
            case CAMPUS_WALLET -> "Pay From Wallet";
            case CASH_COUNTER -> "Confirm Cash Order";
        };
        JButton confirmBtn = ThemeManager.createPrimaryButton(confirmText);

        cancelBtn.addActionListener(e -> {
            decision = Decision.CANCELLED;
            dispose();
        });
        failBtn.addActionListener(e -> {
            decision = Decision.FAILED;
            dispose();
        });
        confirmBtn.addActionListener(e -> {
            decision = Decision.CONFIRMED;
            dispose();
        });

        footer.add(cancelBtn);
        if (method != PaymentMethod.CASH_COUNTER) {
            footer.add(failBtn);
        }
        footer.add(confirmBtn);

        add(header, BorderLayout.NORTH);
        add(body, BorderLayout.CENTER);
        add(footer, BorderLayout.SOUTH);
    }

    private JLabel boldValue(String text) {
        JLabel lbl = new JLabel(text);
        lbl.setFont(ThemeManager.FONT_BODY_BOLD);
        lbl.setForeground(ThemeManager.TEXT_DARK);
        return lbl;
    }

    public Decision getDecision() {
        return decision;
    }
}
