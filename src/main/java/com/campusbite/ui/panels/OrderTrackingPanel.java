package com.campusbite.ui.panels;

import com.campusbite.config.AppConstants;
import com.campusbite.exception.DatabaseOperationException;
import com.campusbite.model.Order;
import com.campusbite.model.OrderItem;
import com.campusbite.model.PaymentRecord;
import com.campusbite.model.Receipt;
import com.campusbite.model.StudentUser;
import com.campusbite.model.Token;
import com.campusbite.model.enums.OrderStatus;
import com.campusbite.service.OrderService;
import com.campusbite.service.ReceiptService;
import com.campusbite.service.TokenService;
import com.campusbite.ui.ThemeManager;
import com.campusbite.ui.dialogs.ReceiptPreviewDialog;
import com.campusbite.ui.model.GenericTableModel;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Student Order Tracking screen displaying order history, live progress bar,
 * token code, line-item details, and receipt viewing.
 */
public class OrderTrackingPanel extends JPanel {

    private final StudentUser student;
    private final OrderService orderService;
    private final TokenService tokenService;
    private final ReceiptService receiptService;

    private final GenericTableModel<Order> orderTableModel;
    private final JTable orderTable;
    private final Map<Long, PaymentRecord> paymentCache = new HashMap<>();
    private final JTextArea detailArea = new JTextArea();
    private final JProgressBar statusProgress = new JProgressBar(0, 100);
    private final JLabel tokenBannerLbl = new JLabel("Select an order to view token & receipt");

    public OrderTrackingPanel(StudentUser student, OrderService orderService,
                              TokenService tokenService, ReceiptService receiptService) {
        this.student = student;
        this.orderService = orderService;
        this.tokenService = tokenService;
        this.receiptService = receiptService;

        this.orderTableModel = new GenericTableModel<>(
                new String[]{"Order #", "Placed At", "Payment Method", "Payment Status", "Grand Total", "Order Status"},
                (o, col) -> {
                    PaymentRecord pay = paymentCache.get(o.getId());
                    return switch (col) {
                        case 0 -> o.getId();
                        case 1 -> o.getCreatedAt();
                        case 2 -> o.getPaymentMethod().getDisplayName();
                        case 3 -> pay != null ? pay.getPaymentStatus() : "-";
                        case 4 -> String.format("%c%.2f", AppConstants.CURRENCY_SYMBOL, o.getGrandTotal());
                        case 5 -> o.getStatus().getLabel();
                        default -> "";
                    };
                }
        );
        this.orderTable = new JTable(orderTableModel);
        buildUI();
        refreshOrders();
    }

    private void buildUI() {
        setLayout(new BorderLayout(0, 10));
        setOpaque(false);

        JPanel top = ThemeManager.createCardPanel();
        top.setLayout(new BorderLayout());
        top.add(ThemeManager.createSectionHeader("My Orders & Tracking"), BorderLayout.WEST);

        JButton refreshBtn = ThemeManager.createPrimaryButton("Refresh Status");
        refreshBtn.addActionListener(e -> refreshOrders());
        top.add(refreshBtn, BorderLayout.EAST);

        JScrollPane tableScroll = new JScrollPane(orderTable);
        orderTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                showSelectedOrderDetails();
            }
        });

        // Bottom detail panel
        JPanel detailCard = ThemeManager.createCardPanel();
        detailCard.setLayout(new BorderLayout(0, 8));

        JPanel detailTop = new JPanel(new BorderLayout(12, 0));
        detailTop.setOpaque(false);
        tokenBannerLbl.setFont(ThemeManager.FONT_SUBTITLE);
        tokenBannerLbl.setForeground(ThemeManager.SIDEBAR_DARK_GREEN);
        statusProgress.setStringPainted(true);
        statusProgress.setForeground(ThemeManager.PRIMARY_ORANGE);
        detailTop.add(tokenBannerLbl, BorderLayout.WEST);
        detailTop.add(statusProgress, BorderLayout.CENTER);

        detailArea.setEditable(false);
        detailArea.setFont(ThemeManager.FONT_MONO);
        JScrollPane detailScroll = new JScrollPane(detailArea);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        actions.setOpaque(false);
        JButton receiptBtn = ThemeManager.createPrimaryButton("View / Save Receipt");
        receiptBtn.addActionListener(e -> openReceipt());
        actions.add(receiptBtn);

        detailCard.add(detailTop, BorderLayout.NORTH);
        detailCard.add(detailScroll, BorderLayout.CENTER);
        detailCard.add(actions, BorderLayout.SOUTH);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, tableScroll, detailCard);
        split.setResizeWeight(0.55);
        split.setBorder(BorderFactory.createEmptyBorder());

        add(top, BorderLayout.NORTH);
        add(split, BorderLayout.CENTER);
    }

    public void refreshOrders() {
        try {
            paymentCache.clear();
            paymentCache.putAll(orderService.getAllPaymentsByOrderId());
            List<Order> orders = orderService.getOrdersForStudent(student.getId());
            orderTableModel.setRows(orders);
            if (!orders.isEmpty() && orderTable.getSelectedRow() == -1) {
                orderTable.setRowSelectionInterval(0, 0);
            }
            showSelectedOrderDetails();
        } catch (DatabaseOperationException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Order Load Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void showSelectedOrderDetails() {
        Order selected = orderTableModel.getRowAt(orderTable.getSelectedRow());
        if (selected == null) {
            detailArea.setText("");
            statusProgress.setValue(0);
            statusProgress.setString("No order selected");
            return;
        }
        try {
            Optional<Token> tokenOpt = tokenService.getTokenForOrder(selected.getId());
            String tokenCode = tokenOpt.map(Token::getTokenCode).orElse("N/A");
            PaymentRecord payment = orderService.getPaymentForOrder(selected.getId())
                    .orElse(paymentCache.get(selected.getId()));
            String payStatus = payment != null ? payment.getPaymentStatus() : "UNKNOWN";
            tokenBannerLbl.setText("Token: " + tokenCode + "  |  Order: " + selected.getStatus().getLabel());

            // Explicit numeric progress conversion (Module 1 type conversion)
            int progressPct = switch (selected.getStatus()) {
                case PLACED -> 25;
                case PREPARING -> 60;
                case READY -> 90;
                case COMPLETED -> 100;
                case CANCELLED -> 0;
            };
            statusProgress.setValue(progressPct);
            statusProgress.setString(selected.getStatus() == OrderStatus.CANCELLED
                    ? "Cancelled"
                    : progressPct + "% (" + selected.getStatus().getLabel() + ")");

            StringBuilder sb = new StringBuilder();
            sb.append("Order #").append(selected.getId()).append(" | Token: ").append(tokenCode).append('\n');
            sb.append("--------------------------------------------------\n");
            for (OrderItem oi : selected.getItems()) {
                sb.append(String.format("%-25s x%-3d  ₹%.2f%n",
                        oi.getItemNameSnapshot(), oi.getQuantity(), oi.getLineTotal()));
            }
            sb.append("--------------------------------------------------\n");
            sb.append(String.format("Total Amount   : ₹%.2f%n", selected.getGrandTotal()));
            sb.append(String.format("Payment Method : %s%n", selected.getPaymentMethod().getDisplayName()));
            sb.append(String.format("Payment Status : %s%s%n", payStatus,
                    payment != null && payment.getTransactionRef() != null
                            ? " (" + payment.getTransactionRef() + ")" : ""));
            sb.append(String.format("Order Status   : %s%n", selected.getStatus().getLabel()));
            detailArea.setText(sb.toString());
        } catch (DatabaseOperationException ex) {
            detailArea.setText("Error loading token details: " + ex.getMessage());
        }
    }

    private void openReceipt() {
        Order selected = orderTableModel.getRowAt(orderTable.getSelectedRow());
        if (selected == null) {
            JOptionPane.showMessageDialog(this, "Select an order first.");
            return;
        }
        try {
            Token token = tokenService.getTokenForOrder(selected.getId()).orElse(null);
            Receipt receipt = receiptService.findByOrderId(selected.getId())
                    .orElse(new Receipt(selected.getId(), "RCPT-" + selected.getId(),
                            receiptService.buildReceiptText(selected, token), null));
            JFrame owner = (JFrame) SwingUtilities.getWindowAncestor(this);
            new ReceiptPreviewDialog(owner, receipt, receiptService).setVisible(true);
        } catch (DatabaseOperationException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Receipt Error", JOptionPane.ERROR_MESSAGE);
        }
    }
}
