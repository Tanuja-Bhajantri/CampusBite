package com.campusbite.ui;

import com.campusbite.model.AdminUser;
import com.campusbite.service.AuthenticationService;
import com.campusbite.service.BillingService;
import com.campusbite.service.MenuService;
import com.campusbite.service.OrderService;
import com.campusbite.service.ReceiptService;
import com.campusbite.service.TokenService;
import com.campusbite.thread.ThreadCoordinator;
import com.campusbite.ui.components.SidebarNavPanel;
import com.campusbite.ui.dialogs.OopInspectorDialog;
import com.campusbite.ui.panels.AdminMenuPanel;
import com.campusbite.ui.panels.AdminOverviewPanel;
import com.campusbite.ui.panels.AdminQueuePanel;
import com.campusbite.ui.panels.AdminReportsPanel;

import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

/**
 * Main Admin Canteen Console frame with dark-green sidebar and CardLayout panels for
 * Overview KPIs, Live Order/Token Queue, Menu Management, and Billing Reports.
 */
public class AdminDashboardFrame extends JFrame {

    private static final String CARD_OVERVIEW = "OVERVIEW";
    private static final String CARD_QUEUE = "QUEUE";
    private static final String CARD_MENU = "MENU";
    private static final String CARD_REPORTS = "REPORTS";

    private final AdminUser admin;
    private final AuthenticationService authService;
    private final MenuService menuService;
    private final OrderService orderService;
    private final TokenService tokenService;
    private final BillingService billingService;
    private final ReceiptService receiptService;
    private final ThreadCoordinator threadCoordinator;
    private final Runnable onLogoutCallback;

    private final CardLayout cardLayout = new CardLayout();
    private final JPanel contentArea = new JPanel(cardLayout);
    private JLabel headerPageLbl;

    private AdminOverviewPanel overviewPanel;
    private AdminQueuePanel queuePanel;
    private AdminMenuPanel menuPanel;
    private AdminReportsPanel reportsPanel;

    public AdminDashboardFrame(AdminUser admin,
                               AuthenticationService authService,
                               MenuService menuService,
                               OrderService orderService,
                               TokenService tokenService,
                               BillingService billingService,
                               ReceiptService receiptService,
                               ThreadCoordinator threadCoordinator,
                               Runnable onLogoutCallback) {
        this.admin = admin;
        this.authService = authService;
        this.menuService = menuService;
        this.orderService = orderService;
        this.tokenService = tokenService;
        this.billingService = billingService;
        this.receiptService = receiptService;
        this.threadCoordinator = threadCoordinator;
        this.onLogoutCallback = onLogoutCallback;

        setTitle(admin.getDashboardTitle());
        setSize(1240, 770);
        setMinimumSize(new Dimension(1000, 640));
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

        buildUI();

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                queuePanel.stopAutoRefresh();
                threadCoordinator.stopKitchenPrep();
                authService.logout();
            }
        });
    }

    private void buildUI() {
        setLayout(new BorderLayout());
        getContentPane().setBackground(ThemeManager.CREAM_BG);

        SidebarNavPanel sidebar = new SidebarNavPanel(
                "Admin Console",
                admin.getFullName(),
                admin.getStaffId() + " • Booth #" + admin.getCounterBooth(),
                this::navigateTo,
                () -> new OopInspectorDialog(this, threadCoordinator).setVisible(true),
                this::handleLogout
        );
        sidebar.addNavItem(CARD_OVERVIEW, "Dashboard Overview");
        sidebar.addNavItem(CARD_QUEUE, "Order & Token Queue");
        sidebar.addNavItem(CARD_MENU, "Food Menu Management");
        sidebar.addNavItem(CARD_REPORTS, "Billing & Reports");
        sidebar.setActiveItem(CARD_OVERVIEW);

        JPanel topBar = new JPanel(new BorderLayout());
        topBar.setBackground(Color.WHITE);
        topBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, ThemeManager.CARD_BORDER),
                BorderFactory.createEmptyBorder(12, 20, 12, 20)
        ));
        headerPageLbl = ThemeManager.createSectionHeader("Admin Overview");
        JLabel boothLbl = new JLabel("Counter Booth #" + admin.getCounterBooth() + "  •  Staff ID: " + admin.getStaffId());
        boothLbl.setFont(ThemeManager.FONT_BODY_BOLD);
        boothLbl.setForeground(ThemeManager.SIDEBAR_DARK_GREEN);
        topBar.add(headerPageLbl, BorderLayout.WEST);
        topBar.add(boothLbl, BorderLayout.EAST);

        overviewPanel = new AdminOverviewPanel(menuService, orderService, tokenService, billingService);
        queuePanel = new AdminQueuePanel(orderService, tokenService, threadCoordinator,
                () -> overviewPanel.refreshOverview());
        menuPanel = new AdminMenuPanel(menuService, () -> overviewPanel.refreshOverview());
        reportsPanel = new AdminReportsPanel(orderService, receiptService);

        contentArea.setOpaque(false);
        contentArea.setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));
        contentArea.add(overviewPanel, CARD_OVERVIEW);
        contentArea.add(queuePanel, CARD_QUEUE);
        contentArea.add(menuPanel, CARD_MENU);
        contentArea.add(reportsPanel, CARD_REPORTS);

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setBackground(ThemeManager.CREAM_BG);
        wrapper.add(topBar, BorderLayout.NORTH);
        wrapper.add(contentArea, BorderLayout.CENTER);

        add(sidebar, BorderLayout.WEST);
        add(wrapper, BorderLayout.CENTER);
    }

    private void navigateTo(String cardKey) {
        cardLayout.show(contentArea, cardKey);
        switch (cardKey) {
            case CARD_OVERVIEW -> {
                headerPageLbl.setText("Admin Overview");
                overviewPanel.refreshOverview();
            }
            case CARD_QUEUE -> {
                headerPageLbl.setText("Order & Token Queue Management");
                queuePanel.refreshQueue();
            }
            case CARD_MENU -> {
                headerPageLbl.setText("Food Menu CRUD Management");
                menuPanel.refreshMenu();
            }
            case CARD_REPORTS -> {
                headerPageLbl.setText("Billing Receipts & Sales Reports");
                reportsPanel.refreshReports();
            }
            default -> { }
        }
    }

    private void handleLogout() {
        queuePanel.stopAutoRefresh();
        threadCoordinator.stopKitchenPrep();
        authService.logout();
        dispose();
        if (onLogoutCallback != null) {
            onLogoutCallback.run();
        }
    }
}
