package com.campusbite.ui.panels;

import com.campusbite.config.AppConstants;
import com.campusbite.exception.DatabaseOperationException;
import com.campusbite.exception.EmptyCartException;
import com.campusbite.exception.InsufficientStockException;
import com.campusbite.model.CartItem;
import com.campusbite.model.Order;
import com.campusbite.model.PaymentRecord;
import com.campusbite.model.Receipt;
import com.campusbite.model.StudentUser;
import com.campusbite.model.Token;
import com.campusbite.model.enums.MenuCategory;
import com.campusbite.model.enums.PaymentMethod;
import com.campusbite.service.AuthenticationService;
import com.campusbite.service.BillingService;
import com.campusbite.service.CartService;
import com.campusbite.service.MenuService;
import com.campusbite.service.OrderService;
import com.campusbite.service.ReceiptService;
import com.campusbite.service.SessionManager;
import com.campusbite.ui.ThemeManager;
import com.campusbite.ui.components.WrapPanel;
import com.campusbite.ui.dialogs.OrderConfirmationDialog;
import com.campusbite.ui.dialogs.PaymentConfirmationDialog;
import com.campusbite.ui.model.GenericTableModel;
import com.campusbite.util.Pair;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.io.File;
import java.util.Map;
import java.util.UUID;

/**
 * Student Shopping Cart, Stack-based Undo, and Checkout &amp; Payment screen.
 */
public class CartCheckoutPanel extends JPanel {

    private StudentUser student;
    private final MenuService menuService;
    private final CartService cartService;
    private final BillingService billingService;
    private final OrderService orderService;
    private final ReceiptService receiptService;
    private final AuthenticationService authService;
    private final Runnable onOrderPlaced;
    private final Runnable onCartUpdated;

    private final GenericTableModel<CartItem> cartTableModel;
    private final JTable cartTable;
    private final DefaultListModel<String> historyModel = new DefaultListModel<>();

    private final JCheckBox discountCheck = new JCheckBox("Apply Student Discount (5%)", true);
    private final JComboBox<PaymentMethod> paymentCombo = new JComboBox<>(PaymentMethod.values());
    private final JLabel subtotalLbl = new JLabel("₹0.00");
    private final JLabel discountLbl = new JLabel("-₹0.00");
    private final JLabel taxLbl = new JLabel("₹0.00");
    private final JLabel grandTotalLbl = new JLabel("₹0.00");
    private final JLabel categorySummaryLbl = new JLabel(" ");
    private final JButton undoBtn = ThemeManager.createSecondaryButton("Undo Last Action (Stack)");
    private final JButton placeOrderBtn = ThemeManager.createPrimaryButton("Place Order & Generate Token");
    private boolean checkoutInProgress = false;

    public CartCheckoutPanel(StudentUser student, MenuService menuService, CartService cartService,
                             BillingService billingService, OrderService orderService,
                             ReceiptService receiptService, AuthenticationService authService,
                             Runnable onOrderPlaced, Runnable onCartUpdated) {
        this.student = student;
        this.menuService = menuService;
        this.cartService = cartService;
        this.billingService = billingService;
        this.orderService = orderService;
        this.receiptService = receiptService;
        this.authService = authService;
        this.onOrderPlaced = onOrderPlaced;
        this.onCartUpdated = onCartUpdated;

        this.cartTableModel = new GenericTableModel<>(
                new String[]{"Item", "Category", "Unit Price", "Qty", "Line Total"},
                (item, col) -> switch (col) {
                    case 0 -> item.getMenuItem().getName();
                    case 1 -> item.getMenuItem().getCategory().getDisplayName();
                    case 2 -> String.format("%c%.2f", AppConstants.CURRENCY_SYMBOL, item.getMenuItem().getPrice());
                    case 3 -> item.getQuantity();
                    case 4 -> String.format("%c%.2f", AppConstants.CURRENCY_SYMBOL, item.getLineTotal());
                    default -> "";
                }
        );
        this.cartTable = new JTable(cartTableModel);
        buildUI();
        refreshCart();
    }

    private void buildUI() {
        setLayout(new BorderLayout());
        setOpaque(false);

        // Left: Cart table + actions + history
        JPanel leftCard = ThemeManager.createCardPanel();
        leftCard.setLayout(new BorderLayout(0, 10));

        JLabel cartTitle = ThemeManager.createSectionHeader("Your Shopping Cart");
        leftCard.add(cartTitle, BorderLayout.NORTH);

        JScrollPane tableScroll = new JScrollPane(cartTable);
        leftCard.add(tableScroll, BorderLayout.CENTER);

        WrapPanel cartActions = new WrapPanel(8, 6);
        cartActions.setOpaque(false);

        JButton plusBtn = ThemeManager.createSecondaryButton("+1 Qty");
        JButton minusBtn = ThemeManager.createSecondaryButton("-1 Qty");
        JButton removeBtn = ThemeManager.createDangerButton("Remove");
        JButton clearCartBtn = ThemeManager.createSecondaryButton("Clear Cart");
        JButton cleanUnavailableBtn = ThemeManager.createSecondaryButton("Remove Unavailable");

        Insets btnMargin = new Insets(6, 12, 6, 12);
        plusBtn.setMargin(btnMargin);
        minusBtn.setMargin(btnMargin);
        removeBtn.setMargin(btnMargin);
        clearCartBtn.setMargin(btnMargin);
        undoBtn.setMargin(btnMargin);
        cleanUnavailableBtn.setMargin(btnMargin);

        plusBtn.addActionListener(e -> adjustSelectedQuantity(1));
        minusBtn.addActionListener(e -> adjustSelectedQuantity(-1));
        removeBtn.addActionListener(e -> removeSelectedItem());
        clearCartBtn.addActionListener(e -> {
            cartService.clearCart();
            refreshCart();
            onCartUpdated.run();
        });
        undoBtn.addActionListener(e -> handleUndo());
        cleanUnavailableBtn.addActionListener(e -> {
            int removed = cartService.removeUnavailableItems();
            refreshCart();
            onCartUpdated.run();
            JOptionPane.showMessageDialog(this, "Removed " + removed + " unavailable item(s) via Iterator.");
        });

        cartActions.add(plusBtn);
        cartActions.add(minusBtn);
        cartActions.add(removeBtn);
        cartActions.add(clearCartBtn);
        cartActions.add(undoBtn);
        cartActions.add(cleanUnavailableBtn);

        JList<String> historyList = new JList<>(historyModel);
        historyList.setFont(ThemeManager.FONT_SMALL);
        JScrollPane histScroll = new JScrollPane(historyList);
        histScroll.setPreferredSize(new Dimension(0, 95));
        histScroll.setBorder(BorderFactory.createTitledBorder("Recent Cart Actions (LinkedList Log)"));

        JPanel southLeft = new JPanel(new BorderLayout(0, 6));
        southLeft.setOpaque(false);
        southLeft.add(cartActions, BorderLayout.NORTH);
        southLeft.add(histScroll, BorderLayout.CENTER);
        leftCard.add(southLeft, BorderLayout.SOUTH);

        leftCard.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                cartActions.revalidate();
            }
        });

        // Right: Checkout & Payment Card
        JPanel rightCard = ThemeManager.createCardPanel();
        rightCard.setLayout(new BorderLayout(0, 12));
        rightCard.setPreferredSize(new Dimension(360, 0));

        JLabel checkoutTitle = ThemeManager.createSectionHeader("Checkout & Billing");
        rightCard.add(checkoutTitle, BorderLayout.NORTH);

        JPanel summaryBody = new JPanel();
        summaryBody.setOpaque(false);
        summaryBody.setLayout(new BoxLayout(summaryBody, BoxLayout.Y_AXIS));

        discountCheck.setOpaque(false);
        discountCheck.setFont(ThemeManager.FONT_BODY_BOLD);
        discountCheck.addActionListener(e -> updateTotalsOnly());

        JPanel breakdownGrid = new JPanel(new GridLayout(4, 2, 8, 10));
        breakdownGrid.setOpaque(false);
        breakdownGrid.setBorder(BorderFactory.createEmptyBorder(10, 0, 10, 0));

        subtotalLbl.setFont(ThemeManager.FONT_BODY_BOLD);
        discountLbl.setFont(ThemeManager.FONT_BODY_BOLD);
        discountLbl.setForeground(ThemeManager.VEG_GREEN);
        taxLbl.setFont(ThemeManager.FONT_BODY_BOLD);
        grandTotalLbl.setFont(ThemeManager.FONT_TITLE);
        grandTotalLbl.setForeground(ThemeManager.PRIMARY_ORANGE);

        breakdownGrid.add(new JLabel("Subtotal:"));
        breakdownGrid.add(subtotalLbl);
        breakdownGrid.add(new JLabel("Student Discount:"));
        breakdownGrid.add(discountLbl);
        breakdownGrid.add(new JLabel("Campus GST (5%):"));
        breakdownGrid.add(taxLbl);
        breakdownGrid.add(new JLabel("Grand Total:"));
        breakdownGrid.add(grandTotalLbl);

        categorySummaryLbl.setFont(ThemeManager.FONT_SMALL);
        categorySummaryLbl.setForeground(ThemeManager.TEXT_MUTED);

        JLabel payLbl = new JLabel("Select Payment Method:");
        payLbl.setFont(ThemeManager.FONT_BODY_BOLD);
        paymentCombo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));

        summaryBody.add(discountCheck);
        summaryBody.add(breakdownGrid);
        summaryBody.add(categorySummaryLbl);
        summaryBody.add(Box.createVerticalStrut(16));
        summaryBody.add(payLbl);
        summaryBody.add(Box.createVerticalStrut(6));
        summaryBody.add(paymentCombo);
        summaryBody.add(Box.createVerticalGlue());

        placeOrderBtn.setPreferredSize(new Dimension(0, 44));
        placeOrderBtn.addActionListener(e -> handlePlaceOrder());

        rightCard.add(summaryBody, BorderLayout.CENTER);
        rightCard.add(placeOrderBtn, BorderLayout.SOUTH);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, leftCard, rightCard);
        split.setResizeWeight(0.65);
        split.setDividerSize(10);
        split.setOpaque(false);
        split.setBorder(BorderFactory.createEmptyBorder());
        add(split, BorderLayout.CENTER);
    }

    public void refreshCart() {
        int prevRow = cartTable.getSelectedRow();
        CartItem prevItem = cartTableModel.getRowAt(prevRow);
        Long prevMenuId = prevItem != null ? prevItem.getMenuItem().getId() : null;

        cartTableModel.setRows(cartService.getCart().getItemsAsList());
        if (prevMenuId != null) {
            restoreSelectionByMenuId(prevMenuId);
        }

        undoBtn.setEnabled(cartService.canUndo());
        undoBtn.setText("Undo (" + cartService.getUndoDepth() + ")");

        historyModel.clear();
        for (String log : cartService.getCart().getActionHistory()) {
            historyModel.addElement(log);
        }
        updateTotalsOnly();
    }

    private void updateTotalsOnly() {
        double subtotal = cartService.getCart().calculateSubtotal();
        double rate = discountCheck.isSelected() ? student.getDiscountRate() : 0.0;
        double discount = billingService.calculateDiscountAmount(subtotal, rate);
        double taxable = Math.max(0.0, subtotal - discount);
        double tax = billingService.calculateTaxAmount(taxable);
        double total = billingService.calculateTotal(subtotal, rate);

        subtotalLbl.setText(String.format("%c%.2f", AppConstants.CURRENCY_SYMBOL, subtotal));
        discountLbl.setText(String.format("-%c%.2f", AppConstants.CURRENCY_SYMBOL, discount));
        taxLbl.setText(String.format("%c%.2f", AppConstants.CURRENCY_SYMBOL, tax));
        grandTotalLbl.setText(String.format("%c%.2f", AppConstants.CURRENCY_SYMBOL, total));

        Map<MenuCategory, Double> cats = cartService.getCart().getCategoryTotals();
        if (cats.isEmpty()) {
            categorySummaryLbl.setText("Cart is empty.");
        } else {
            StringBuilder sb = new StringBuilder("<html>Category Split: ");
            for (Map.Entry<MenuCategory, Double> e : cats.entrySet()) {
                sb.append(e.getKey().getDisplayName()).append(" (₹")
                  .append(String.format("%.0f", e.getValue())).append(")  ");
            }
            sb.append("</html>");
            categorySummaryLbl.setText(sb.toString());
        }
    }

    private void adjustSelectedQuantity(int delta) {
        int row = cartTable.getSelectedRow();
        CartItem selected = cartTableModel.getRowAt(row);
        if (selected == null) {
            JOptionPane.showMessageDialog(this, "Select an item in the cart first.");
            return;
        }
        long selectedItemId = selected.getMenuItem().getId();
        try {
            cartService.updateQuantity(selectedItemId, selected.getQuantity() + delta);
            refreshCart();
            restoreSelectionByMenuId(selectedItemId);
            onCartUpdated.run();
        } catch (InsufficientStockException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Stock Limit", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void restoreSelectionByMenuId(long menuItemId) {
        for (int i = 0; i < cartTableModel.getRowCount(); i++) {
            CartItem rowItem = cartTableModel.getRowAt(i);
            if (rowItem != null && rowItem.getMenuItem().getId() == menuItemId) {
                cartTable.setRowSelectionInterval(i, i);
                return;
            }
        }
    }

    private void removeSelectedItem() {
        int row = cartTable.getSelectedRow();
        CartItem selected = cartTableModel.getRowAt(row);
        if (selected == null) {
            return;
        }
        cartService.removeItem(selected.getMenuItem().getId());
        refreshCart();
        onCartUpdated.run();
    }

    private void handleUndo() {
        try {
            cartService.undoLastAction(menuService.getMenuLookupCache());
            refreshCart();
            onCartUpdated.run();
        } catch (EmptyCartException | DatabaseOperationException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Undo", JOptionPane.INFORMATION_MESSAGE);
        }
    }

    private void handlePlaceOrder() {
        if (checkoutInProgress) {
            return;
        }
        if (cartService.getCart().isEmpty()) {
            JOptionPane.showMessageDialog(this, "Cannot place order: your shopping cart is empty.",
                    "Checkout Notice", JOptionPane.WARNING_MESSAGE);
            return;
        }
        checkoutInProgress = true;
        placeOrderBtn.setEnabled(false);

        try {
            if (SessionManager.getCurrentUser() instanceof StudentUser activeStudent) {
                this.student = activeStudent;
            }
            PaymentMethod method = (PaymentMethod) paymentCombo.getSelectedItem();
            double subtotal = cartService.getCart().calculateSubtotal();
            double discountRate = discountCheck.isSelected() ? student.getDiscountRate() : 0.0;
            double finalAmount = billingService.calculateTotal(subtotal, discountRate);

            JFrame owner = (JFrame) SwingUtilities.getWindowAncestor(this);
            PaymentConfirmationDialog confirmDialog = new PaymentConfirmationDialog(
                    owner, student, method, finalAmount, cartService.getCart().getTotalItemCount());
            confirmDialog.setVisible(true);

            PaymentConfirmationDialog.Decision decision = confirmDialog.getDecision();
            if (decision == PaymentConfirmationDialog.Decision.CANCELLED) {
                JOptionPane.showMessageDialog(this,
                        "Payment cancelled. No order was created and your cart items are preserved.",
                        "Payment Cancelled", JOptionPane.INFORMATION_MESSAGE);
                return;
            }
            if (decision == PaymentConfirmationDialog.Decision.FAILED) {
                JOptionPane.showMessageDialog(this,
                        "Payment failed (" + method.getDisplayName() + "). Order was not placed.",
                        "Payment Failed", JOptionPane.ERROR_MESSAGE);
                return;
            }

            String checkoutKey = UUID.randomUUID().toString();
            Pair<Order, Token> placed = orderService.placeOrder(
                    student,
                    cartService.getCart(),
                    method,
                    discountCheck.isSelected(),
                    new File(AppConstants.RECEIPTS_DIR),
                    true,
                    checkoutKey
            );
            if (authService.refreshCurrentUser() instanceof StudentUser refreshed) {
                this.student = refreshed;
            }
            refreshCart();
            onCartUpdated.run();
            onOrderPlaced.run();

            Order savedOrder = placed.getFirst();
            Token token = placed.getSecond();
            PaymentRecord payment = orderService.getPaymentForOrder(savedOrder.getId()).orElse(null);
            Receipt receipt = receiptService.findByOrderId(savedOrder.getId())
                    .orElse(new Receipt(savedOrder.getId(),
                            "RCPT-" + token.getTokenCode(),
                            receiptService.buildReceiptText(savedOrder, token),
                            null));

            new OrderConfirmationDialog(owner, savedOrder, token, payment, receipt, receiptService)
                    .setVisible(true);
        } catch (EmptyCartException | InsufficientStockException | IllegalStateException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Checkout Notice", JOptionPane.WARNING_MESSAGE);
        } catch (DatabaseOperationException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Database Error", JOptionPane.ERROR_MESSAGE);
        } finally {
            checkoutInProgress = false;
            placeOrderBtn.setEnabled(true);
        }
    }
}
