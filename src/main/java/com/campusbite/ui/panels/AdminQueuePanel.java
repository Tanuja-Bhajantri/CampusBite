package com.campusbite.ui.panels;

import com.campusbite.config.AppConstants;
import com.campusbite.dao.OrderDAO;
import com.campusbite.exception.DatabaseOperationException;
import com.campusbite.exception.InvalidOrderStateException;
import com.campusbite.model.Order;
import com.campusbite.model.PaymentRecord;
import com.campusbite.model.Token;
import com.campusbite.model.enums.OrderStatus;
import com.campusbite.service.OrderService;
import com.campusbite.service.TokenService;
import com.campusbite.thread.ThreadCoordinator;
import com.campusbite.ui.ThemeManager;
import com.campusbite.ui.components.WrapPanel;
import com.campusbite.ui.model.GenericTableModel;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JToggleButton;
import javax.swing.ListSelectionModel;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Admin Order &amp; Kitchen Token Queue Management screen.
 * Allows advancing statuses ({@code PLACED -> PREPARING -> READY -> COMPLETED}),
 * cancelling with stock restoration, and toggling the background {@code KitchenPrepThread}.
 */
public class AdminQueuePanel extends JPanel {

    private final OrderService orderService;
    private final TokenService tokenService;
    private final ThreadCoordinator threadCoordinator;
    private final Runnable onOrdersChanged;

    private final JComboBox<String> statusFilterCombo = new JComboBox<>();
    private final GenericTableModel<Order> tableModel;
    private final JTable ordersTable;
    private final Map<Long, String> tokenCodeCache = new HashMap<>();
    private final Map<Long, String> paymentStatusCache = new HashMap<>();
    private final JToggleButton autoKitchenToggle = new JToggleButton("Auto Kitchen Thread: OFF");

    private final JButton prepBtn = ThemeManager.createSecondaryButton("Start Preparing");
    private final JButton readyBtn = ThemeManager.createPrimaryButton("Mark Ready for Pickup");
    private final JButton completeBtn = ThemeManager.createPrimaryButton("Mark Completed / Delivered");
    private final JButton cancelBtn = ThemeManager.createDangerButton("Cancel & Restore Stock");
    private final JLabel queueInfoLbl = new JLabel("Select an order row to manage its status.");
    private final Timer autoRefreshTimer;

    public AdminQueuePanel(OrderService orderService, TokenService tokenService,
                           ThreadCoordinator threadCoordinator, Runnable onOrdersChanged) {
        this.orderService = orderService;
        this.tokenService = tokenService;
        this.threadCoordinator = threadCoordinator;
        this.onOrdersChanged = onOrdersChanged;

        this.tableModel = new GenericTableModel<>(
                new String[]{"Order #", "Token Code", "Student", "Items", "Total", "Payment Method", "Payment Status", "Order Status"},
                (o, col) -> switch (col) {
                    case 0 -> o.getId();
                    case 1 -> tokenCodeCache.getOrDefault(o.getId(), "-");
                    case 2 -> o.getStudentName();
                    case 3 -> o.getItems().size() + " item(s)";
                    case 4 -> String.format("%c%.2f", AppConstants.CURRENCY_SYMBOL, o.getGrandTotal());
                    case 5 -> o.getPaymentMethod().getDisplayName();
                    case 6 -> paymentStatusCache.getOrDefault(o.getId(), "UNKNOWN");
                    case 7 -> o.getStatus().getLabel();
                    default -> "";
                }
        );
        this.ordersTable = new JTable(tableModel);
        this.ordersTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        this.autoRefreshTimer = new Timer(1200, e -> {
            if (autoKitchenToggle.isSelected()) {
                refreshQueue();
                onOrdersChanged.run();
            } else {
                ((Timer) e.getSource()).stop();
            }
        });
        buildUI();
        refreshQueue();
    }

    private void buildUI() {
        setLayout(new BorderLayout(0, 12));
        setOpaque(false);

        JPanel topBar = ThemeManager.createCardPanel();
        topBar.setLayout(new BorderLayout());

        JPanel leftFilter = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        leftFilter.setOpaque(false);
        statusFilterCombo.addItem("ALL ORDERS");
        for (OrderStatus st : OrderStatus.values()) {
            statusFilterCombo.addItem(st.name());
        }
        statusFilterCombo.addActionListener(e -> refreshQueue());

        JButton refreshBtn = ThemeManager.createSecondaryButton("Refresh Queue");
        refreshBtn.addActionListener(e -> refreshQueue());

        leftFilter.add(new JLabel("Filter Status:"));
        leftFilter.add(statusFilterCombo);
        leftFilter.add(refreshBtn);

        autoKitchenToggle.setFont(ThemeManager.FONT_BODY_BOLD);
        autoKitchenToggle.addActionListener(e -> toggleKitchenSimulation());

        topBar.add(leftFilter, BorderLayout.WEST);
        topBar.add(autoKitchenToggle, BorderLayout.EAST);

        JPanel tableCard = ThemeManager.createCardPanel();
        tableCard.setLayout(new BorderLayout(0, 10));
        tableCard.add(new JScrollPane(ordersTable), BorderLayout.CENTER);

        ordersTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                syncSelectedOrderButtons();
            }
        });

        JPanel bottomBar = new JPanel(new BorderLayout(0, 6));
        bottomBar.setOpaque(false);

        queueInfoLbl.setFont(ThemeManager.FONT_SMALL);
        queueInfoLbl.setForeground(ThemeManager.TEXT_MUTED);

        WrapPanel actions = new WrapPanel(8, 4);
        actions.setOpaque(false);

        prepBtn.addActionListener(e -> transitionSelected(OrderStatus.PREPARING));
        readyBtn.addActionListener(e -> transitionSelected(OrderStatus.READY));
        completeBtn.addActionListener(e -> transitionSelected(OrderStatus.COMPLETED));
        cancelBtn.addActionListener(e -> transitionSelected(OrderStatus.CANCELLED));

        actions.add(prepBtn);
        actions.add(readyBtn);
        actions.add(completeBtn);
        actions.add(cancelBtn);

        bottomBar.add(queueInfoLbl, BorderLayout.NORTH);
        bottomBar.add(actions, BorderLayout.CENTER);
        tableCard.add(bottomBar, BorderLayout.SOUTH);

        add(topBar, BorderLayout.NORTH);
        add(tableCard, BorderLayout.CENTER);
        updateActionButtons(null, null);
    }

    public void refreshQueue() {
        Order currentSelection = tableModel.getRowAt(ordersTable.getSelectedRow());
        Long selectedId = currentSelection != null ? currentSelection.getId() : null;
        try {
            tokenCodeCache.clear();
            for (Token t : tokenService.getAllTokens()) {
                tokenCodeCache.put(t.getOrderId(), t.getTokenCode());
            }
            paymentStatusCache.clear();
            for (Map.Entry<Long, PaymentRecord> e : orderService.getAllPaymentsByOrderId().entrySet()) {
                paymentStatusCache.put(e.getKey(), e.getValue().getPaymentStatus());
            }
            String filter = (String) statusFilterCombo.getSelectedItem();
            List<Order> rows = (filter == null || "ALL ORDERS".equals(filter))
                    ? orderService.getAllOrders()
                    : orderService.getOrdersByStatus(OrderStatus.valueOf(filter));
            tableModel.setRows(rows);
            if (selectedId != null) {
                restoreSelectionByOrderId(selectedId);
            }
            syncSelectedOrderButtons();
        } catch (DatabaseOperationException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(),
                    "Queue Load Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void syncSelectedOrderButtons() {
        Order selected = tableModel.getRowAt(ordersTable.getSelectedRow());
        if (selected == null || selected.getId() == null) {
            updateActionButtons(null, null);
            queueInfoLbl.setText("Select an order row to manage its status.");
            return;
        }
        try {
            Optional<Order> latestOpt = orderService.findOrderById(selected.getId());
            if (latestOpt.isEmpty()) {
                updateActionButtons(null, null);
                queueInfoLbl.setText("Selected order no longer exists.");
                return;
            }
            Order latest = latestOpt.get();
            if (latest.getStatus() != selected.getStatus()) {
                selected.setStatus(latest.getStatus());
                tableModel.fireTableDataChanged();
                restoreSelectionByOrderId(latest.getId());
            }
            String payStatus = orderService.getPaymentForOrder(latest.getId())
                    .map(PaymentRecord::getPaymentStatus)
                    .orElse(paymentStatusCache.getOrDefault(latest.getId(), "UNKNOWN"));
            paymentStatusCache.put(latest.getId(), payStatus);
            updateActionButtons(latest.getStatus(), payStatus);
            queueInfoLbl.setText("Order #" + latest.getId()
                    + " • Status: " + latest.getStatus().getLabel()
                    + " • Payment: " + payStatus);
        } catch (DatabaseOperationException ex) {
            updateActionButtons(selected.getStatus(),
                    paymentStatusCache.getOrDefault(selected.getId(), "UNKNOWN"));
        }
    }

    private void updateActionButtons(OrderStatus status, String paymentStatus) {
        boolean paymentBlocked = "FAILED".equalsIgnoreCase(paymentStatus)
                || "CANCELLED".equalsIgnoreCase(paymentStatus);
        if (status == null || paymentBlocked) {
            prepBtn.setEnabled(false);
            readyBtn.setEnabled(false);
            completeBtn.setEnabled(false);
            cancelBtn.setEnabled(false);
            return;
        }
        switch (status) {
            case PLACED -> {
                prepBtn.setEnabled(true);
                readyBtn.setEnabled(false);
                completeBtn.setEnabled(false);
                cancelBtn.setEnabled(true);
            }
            case PREPARING -> {
                prepBtn.setEnabled(false);
                readyBtn.setEnabled(true);
                completeBtn.setEnabled(false);
                cancelBtn.setEnabled(true);
            }
            case READY -> {
                prepBtn.setEnabled(false);
                readyBtn.setEnabled(false);
                completeBtn.setEnabled(true);
                cancelBtn.setEnabled(false);
            }
            case COMPLETED, CANCELLED -> {
                prepBtn.setEnabled(false);
                readyBtn.setEnabled(false);
                completeBtn.setEnabled(false);
                cancelBtn.setEnabled(false);
            }
        }
    }

    private void transitionSelected(OrderStatus nextStatus) {
        Order selected = tableModel.getRowAt(ordersTable.getSelectedRow());
        if (selected == null) {
            JOptionPane.showMessageDialog(this, "Select an order row first.");
            return;
        }
        try {
            Optional<Order> latestOpt = orderService.findOrderById(selected.getId());
            if (latestOpt.isEmpty()) {
                refreshQueue();
                return;
            }
            Order latest = latestOpt.get();
            if (latest.getStatus() != selected.getStatus() || !latest.getStatus().canTransitionTo(nextStatus)) {
                // Status was updated in background (e.g. Auto Kitchen Thread) or action is already completed
                refreshQueue();
                onOrdersChanged.run();
                queueInfoLbl.setText("Order #" + latest.getId() + " is currently "
                        + latest.getStatus().getLabel() + ". Queue refreshed.");
                return;
            }

            orderService.advanceOrderStatus(latest.getId(), nextStatus);
            refreshQueue();
            onOrdersChanged.run();
            queueInfoLbl.setText("Order #" + latest.getId() + " updated to " + nextStatus.getLabel() + ".");
        } catch (InvalidOrderStateException ex) {
            // Concurrent status change between check and update: refresh quietly instead of showing error
            refreshQueue();
            onOrdersChanged.run();
            queueInfoLbl.setText("Order status changed concurrently. Queue refreshed.");
        } catch (DatabaseOperationException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(),
                    "Update Failed", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void toggleKitchenSimulation() {
        if (autoKitchenToggle.isSelected()) {
            threadCoordinator.startKitchenPrep(new OrderDAO(), 2000L);
            autoKitchenToggle.setText("Auto Kitchen Thread: ON");
            autoRefreshTimer.start();
            try {
                for (Order o : orderService.getOrdersByStatus(OrderStatus.PLACED)) {
                    threadCoordinator.getKitchenQueue().enqueue(o);
                }
            } catch (DatabaseOperationException ignored) {
            }
        } else {
            stopAutoRefresh();
            threadCoordinator.stopKitchenPrep();
            autoKitchenToggle.setText("Auto Kitchen Thread: OFF");
        }
    }

    public void stopAutoRefresh() {
        if (autoRefreshTimer.isRunning()) {
            autoRefreshTimer.stop();
        }
    }

    public boolean selectOrderById(long orderId) {
        return restoreSelectionByOrderId(orderId);
    }

    private boolean restoreSelectionByOrderId(long orderId) {
        for (int i = 0; i < tableModel.getRowCount(); i++) {
            Order row = tableModel.getRowAt(i);
            if (row != null && row.getId() != null && row.getId() == orderId) {
                ordersTable.setRowSelectionInterval(i, i);
                return true;
            }
        }
        return false;
    }

    public boolean isStartPreparingEnabled() {
        return prepBtn.isEnabled();
    }

    public boolean isMarkReadyEnabled() {
        return readyBtn.isEnabled();
    }

    public boolean isMarkCompletedEnabled() {
        return completeBtn.isEnabled();
    }

    public boolean isCancelEnabled() {
        return cancelBtn.isEnabled();
    }

    public String getQueueInfoText() {
        return queueInfoLbl.getText();
    }

    public void clickStartPreparing() {
        prepBtn.doClick();
    }

    public void clickMarkReady() {
        readyBtn.doClick();
    }

    public void clickMarkCompleted() {
        completeBtn.doClick();
    }
}
