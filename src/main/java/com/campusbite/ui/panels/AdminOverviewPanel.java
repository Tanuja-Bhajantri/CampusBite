package com.campusbite.ui.panels;

import com.campusbite.config.AppConstants;
import com.campusbite.exception.DatabaseOperationException;
import com.campusbite.model.MenuItem;
import com.campusbite.model.Order;
import com.campusbite.model.enums.MenuCategory;
import com.campusbite.model.enums.OrderStatus;
import com.campusbite.service.BillingService;
import com.campusbite.service.MenuService;
import com.campusbite.service.OrderService;
import com.campusbite.service.TokenService;
import com.campusbite.ui.ThemeManager;
import com.campusbite.ui.components.StatCardPanel;
import com.campusbite.ui.model.GenericTableModel;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Admin Dashboard Overview showing KPI summary cards, TreeMap category revenue,
 * and low-stock / hourly order metrics.
 */
public class AdminOverviewPanel extends JPanel {

    private final MenuService menuService;
    private final OrderService orderService;
    private final TokenService tokenService;
    private final BillingService billingService;

    private final StatCardPanel ordersCard = new StatCardPanel("Total Orders", "0", "All placed orders", ThemeManager.INFO_BLUE);
    private final StatCardPanel revenueCard = new StatCardPanel("Total Revenue", "₹0.00", "Excludes cancelled", ThemeManager.VEG_GREEN);
    private final StatCardPanel tokensCard = new StatCardPanel("Active Tokens", "0", "Waiting / Preparing / Ready", ThemeManager.PRIMARY_ORANGE);
    private final StatCardPanel lowStockCard = new StatCardPanel("Low Stock Alerts", "0", "Items with stock <= 5", ThemeManager.NON_VEG_RED);

    private final JLabel peakHourLbl = new JLabel("Peak Hour: -");
    private final GenericTableModel<Map.Entry<MenuCategory, Double>> categoryModel;
    private final GenericTableModel<MenuItem> lowStockModel;

    public AdminOverviewPanel(MenuService menuService, OrderService orderService,
                              TokenService tokenService, BillingService billingService) {
        this.menuService = menuService;
        this.orderService = orderService;
        this.tokenService = tokenService;
        this.billingService = billingService;

        this.categoryModel = new GenericTableModel<>(
                new String[]{"Category (TreeMap Sorted)", "Revenue"},
                (entry, col) -> switch (col) {
                    case 0 -> entry.getKey().getDisplayName();
                    case 1 -> String.format("%c%.2f", AppConstants.CURRENCY_SYMBOL, entry.getValue());
                    default -> "";
                }
        );
        this.lowStockModel = new GenericTableModel<>(
                new String[]{"Item Name", "Category", "Stock Remaining"},
                (item, col) -> switch (col) {
                    case 0 -> item.getName();
                    case 1 -> item.getCategory().getDisplayName();
                    case 2 -> item.getStockQty();
                    default -> "";
                }
        );

        buildUI();
        refreshOverview();
    }

    private void buildUI() {
        setLayout(new BorderLayout(0, 14));
        setOpaque(false);

        JPanel kpiGrid = new JPanel(new GridLayout(1, 4, 14, 0));
        kpiGrid.setOpaque(false);
        kpiGrid.add(ordersCard);
        kpiGrid.add(revenueCard);
        kpiGrid.add(tokensCard);
        kpiGrid.add(lowStockCard);

        JPanel centerGrid = new JPanel(new GridLayout(1, 2, 14, 0));
        centerGrid.setOpaque(false);

        JPanel catCard = ThemeManager.createCardPanel();
        catCard.setLayout(new BorderLayout(0, 8));
        catCard.add(new JLabel("Category Revenue Breakdown (TreeMap)"), BorderLayout.NORTH);
        catCard.add(new JScrollPane(new JTable(categoryModel)), BorderLayout.CENTER);

        JPanel stockCard = ThemeManager.createCardPanel();
        stockCard.setLayout(new BorderLayout(0, 8));
        stockCard.add(new JLabel("Low-Stock Menu Items (<= 5 units)"), BorderLayout.NORTH);
        stockCard.add(new JScrollPane(new JTable(lowStockModel)), BorderLayout.CENTER);

        centerGrid.add(catCard);
        centerGrid.add(stockCard);

        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);
        peakHourLbl.setFont(ThemeManager.FONT_BODY_BOLD);
        peakHourLbl.setForeground(ThemeManager.SIDEBAR_DARK_GREEN);
        JButton refreshBtn = ThemeManager.createPrimaryButton("Refresh Dashboard Metrics");
        refreshBtn.addActionListener(e -> refreshOverview());
        footer.add(peakHourLbl, BorderLayout.WEST);
        footer.add(refreshBtn, BorderLayout.EAST);

        add(kpiGrid, BorderLayout.NORTH);
        add(centerGrid, BorderLayout.CENTER);
        add(footer, BorderLayout.SOUTH);
    }

    public void refreshOverview() {
        try {
            List<Order> allOrders = orderService.getAllOrders();
            List<MenuItem> allMenu = menuService.getAllMenuItems();
            int activeTokens = tokenService.getActiveTokens().size();
            List<MenuItem> lowStock = menuService.getLowStockItems(5);

            long nonCancelled = allOrders.stream()
                    .filter(o -> o.getStatus() != OrderStatus.CANCELLED)
                    .count();
            double totalRevenue = billingService.calculateTotalRevenue(allOrders);

            ordersCard.updateMetric(String.valueOf(nonCancelled), "Total recorded: " + allOrders.size());
            revenueCard.updateMetric(String.format("%c%.2f", AppConstants.CURRENCY_SYMBOL, totalRevenue),
                    "Includes GST (5%)");
            tokensCard.updateMetric(String.valueOf(activeTokens), "Live kitchen queue");
            lowStockCard.updateMetric(String.valueOf(lowStock.size()), "Out of " + allMenu.size() + " menu items");

            Map<Long, MenuCategory> catLookup = new HashMap<>();
            for (MenuItem mi : allMenu) {
                catLookup.put(mi.getId(), mi.getCategory());
            }
            Map<MenuCategory, Double> revByCat = billingService.calculateRevenueByCategory(allOrders, catLookup);
            categoryModel.setRows(new ArrayList<>(revByCat.entrySet()));
            lowStockModel.setRows(lowStock);

            int[] hourly = billingService.calculateHourlyOrderCounts(allOrders);
            int peakHour = 0;
            for (int h = 1; h < hourly.length; h++) {
                if (hourly[h] > hourly[peakHour]) {
                    peakHour = h;
                }
            }
            peakHourLbl.setText(hourly[peakHour] > 0
                    ? String.format("Peak Hour (int[24]): %02d:00 (%d orders)", peakHour, hourly[peakHour])
                    : "Peak Hour (int[24]): No orders yet");
        } catch (DatabaseOperationException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(),
                    "Overview Refresh Error", JOptionPane.ERROR_MESSAGE);
        }
    }
}
