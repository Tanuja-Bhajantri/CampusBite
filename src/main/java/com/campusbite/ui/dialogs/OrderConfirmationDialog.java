package com.campusbite.ui.dialogs;

import com.campusbite.config.AppConstants;
import com.campusbite.model.Order;
import com.campusbite.model.PaymentRecord;
import com.campusbite.model.Receipt;
import com.campusbite.model.Token;
import com.campusbite.service.ReceiptService;
import com.campusbite.ui.ThemeManager;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridLayout;

/**
 * Order Confirmation screen displayed after transactional checkout succeeds.
 * Shows Order ID, Token Number, Amount, Payment Method, Payment Status, and Order Status.
 */
public class OrderConfirmationDialog extends JDialog {

    private final Order order;
    private final Token token;
    private final PaymentRecord payment;
    private final Receipt receipt;
    private final ReceiptService receiptService;

    public OrderConfirmationDialog(Frame owner, Order order, Token token,
                                   PaymentRecord payment, Receipt receipt,
                                   ReceiptService receiptService) {
        super(owner, "Order Confirmed - " + token.getTokenCode(), true);
        this.order = order;
        this.token = token;
        this.payment = payment;
        this.receipt = receipt;
        this.receiptService = receiptService;
        buildUI();
    }

    private void buildUI() {
        setSize(500, 470);
        setLocationRelativeTo(getOwner());
        setLayout(new BorderLayout(0, 12));
        getContentPane().setBackground(ThemeManager.CREAM_BG);

        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(ThemeManager.SIDEBAR_DARK_GREEN);
        header.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));
        JLabel title = new JLabel("Order Confirmed & Token Issued");
        title.setFont(ThemeManager.FONT_SUBTITLE);
        title.setForeground(Color.WHITE);
        header.add(title, BorderLayout.WEST);

        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setBorder(BorderFactory.createEmptyBorder(10, 20, 8, 20));
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));

        // Prominent Token Banner
        JPanel tokenBox = new JPanel(new BorderLayout(0, 4));
        tokenBox.setBackground(ThemeManager.SOFT_ORANGE_BG);
        tokenBox.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(ThemeManager.PRIMARY_ORANGE, 2, true),
                BorderFactory.createEmptyBorder(12, 16, 12, 16)
        ));
        JLabel tokenCaption = new JLabel("YOUR PICKUP TOKEN NUMBER", SwingConstants.CENTER);
        tokenCaption.setFont(ThemeManager.FONT_SMALL);
        tokenCaption.setForeground(ThemeManager.PRIMARY_ORANGE);
        JLabel tokenCodeLbl = new JLabel(token.getTokenCode(), SwingConstants.CENTER);
        tokenCodeLbl.setFont(ThemeManager.FONT_TOKEN_BIG);
        tokenCodeLbl.setForeground(ThemeManager.TEXT_DARK);
        tokenBox.add(tokenCaption, BorderLayout.NORTH);
        tokenBox.add(tokenCodeLbl, BorderLayout.CENTER);

        // Confirmation Details Grid
        JPanel detailsCard = ThemeManager.createCardPanel();
        detailsCard.setLayout(new GridLayout(6, 2, 10, 10));

        detailsCard.add(new JLabel("Order ID:"));
        detailsCard.add(boldValue("#" + order.getId()));

        detailsCard.add(new JLabel("Token Number:"));
        detailsCard.add(boldValue(token.getTokenCode()));

        detailsCard.add(new JLabel("Amount:"));
        JLabel amtLbl = boldValue(String.format("%c%.2f", AppConstants.CURRENCY_SYMBOL, order.getGrandTotal()));
        amtLbl.setForeground(ThemeManager.PRIMARY_ORANGE);
        detailsCard.add(amtLbl);

        detailsCard.add(new JLabel("Payment Method:"));
        detailsCard.add(boldValue(order.getPaymentMethod().getDisplayName()));

        detailsCard.add(new JLabel("Payment Status:"));
        String payStatus = payment != null ? payment.getPaymentStatus() : "SUCCESS";
        JLabel payStatusLbl = boldValue(payStatus
                + (payment != null && payment.getTransactionRef() != null
                ? " (" + payment.getTransactionRef() + ")" : ""));
        payStatusLbl.setForeground("SUCCESS".equals(payStatus) ? ThemeManager.VEG_GREEN : ThemeManager.WARNING_AMBER);
        detailsCard.add(payStatusLbl);

        detailsCard.add(new JLabel("Order Status:"));
        JLabel orderStatusLbl = boldValue(order.getStatus().getLabel());
        orderStatusLbl.setForeground(ThemeManager.INFO_BLUE);
        detailsCard.add(orderStatusLbl);

        body.add(tokenBox);
        body.add(Box.createVerticalStrut(14));
        body.add(detailsCard);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 10));
        footer.setOpaque(false);
        JButton receiptBtn = ThemeManager.createSecondaryButton("View / Save Receipt");
        JButton doneBtn = ThemeManager.createPrimaryButton("Done");

        receiptBtn.addActionListener(e -> {
            new ReceiptPreviewDialog((Frame) getOwner(), receipt, receiptService).setVisible(true);
        });
        doneBtn.addActionListener(e -> dispose());

        footer.add(receiptBtn);
        footer.add(doneBtn);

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
}
