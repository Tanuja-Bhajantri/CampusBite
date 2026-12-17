package com.campusbite.ui;

import com.campusbite.config.AppConstants;
import com.campusbite.model.StudentUser;
import com.campusbite.service.AuthenticationService;
import com.campusbite.service.BillingService;
import com.campusbite.service.CartService;
import com.campusbite.service.MenuService;
import com.campusbite.service.OrderService;
import com.campusbite.service.ReceiptService;
import com.campusbite.service.SessionManager;
import com.campusbite.service.TokenService;
import com.campusbite.thread.ThreadCoordinator;
import com.campusbite.ui.components.SidebarNavPanel;
import com.campusbite.ui.dialogs.OopInspectorDialog;
import com.campusbite.ui.panels.CartCheckoutPanel;
import com.campusbite.ui.panels.MenuBrowserPanel;
import com.campusbite.ui.panels.OrderTrackingPanel;
import com.campusbite.ui.panels.TokenDisplayPanel;

import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

/**
 * Main Student Portal frame featuring a dark-green navigation sidebar, cream canvas,
 * live wallet balance header, and CardLayout screens for Menu, Cart/Checkout,
 * Token Display, and Order Tracking.
 */
public class StudentDashboardFrame extends JFrame {

    private static final String CARD_MENU = "MENU";
    private static final String CARD_CART = "CART";
    private static final String CARD_TOKENS = "TOKENS";
    private static final String CARD_ORDERS = "ORDERS";

    private StudentUser student;
    private final AuthenticationService authService;
    private final MenuService menuService;
    private final CartService cartService;
    private final BillingService billingService;
    private final OrderService orderService;
    private final TokenService tokenService;
    private final ReceiptService receiptService;
    private final ThreadCoordinator threadCoordinator;
    private final Runnable onLogoutCallback;

    private final CardLayout cardLayout = new CardLayout();
    private final JPanel contentArea = new JPanel(cardLayout);
    private SidebarNavPanel sidebar;
    private JLabel walletBadgeLbl;
    private JLabel headerPageLbl;

    private MenuBrowserPanel menuPanel;
    private CartCheckoutPanel cartPanel;
    private TokenDisplayPanel tokenPanel;
    private OrderTrackingPanel ordersPanel;

    public StudentDashboardFrame(StudentUser student,
                                 AuthenticationService authService,
                                 MenuService menuService,
                                 CartService cartService,
                                 BillingService billingService,
                                 OrderService orderService,
                                 TokenService tokenService,
                                 ReceiptService receiptService,
                                 ThreadCoordinator threadCoordinator,
                                 Runnable onLogoutCallback) {
        this.student = student;
        this.authService = authService;
        this.menuService = menuService;
        this.cartService = cartService;
        this.billingService = billingService;
        this.orderService = orderService;
        this.tokenService = tokenService;
        this.receiptService = receiptService;
        this.threadCoordinator = threadCoordinator;
        this.onLogoutCallback = onLogoutCallback;

        setTitle(student.getDashboardTitle());
        setSize(1220, 760);
        setMinimumSize(new DimensionCompat(980, 640));
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

        buildUI();
        startBackgroundPoller();

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                threadCoordinator.stopTokenPoller();
                authService.logout();
            }
        });
    }

    private void buildUI() {
        setLayout(new BorderLayout());
        getContentPane().setBackground(ThemeManager.CREAM_BG);

        sidebar = new SidebarNavPanel(
                "Student Portal",
                student.getFullName(),
                student.getRollNumber() + " • " + student.getDepartment(),
                this::navigateTo,
                () -> new OopInspectorDialog(this, threadCoordinator).setVisible(true),
                this::handleLogout
        );
        sidebar.addNavItem(CARD_MENU, "Food Menu");
        sidebar.addNavItem(CARD_CART, "Cart & Checkout (0)");
        sidebar.addNavItem(CARD_TOKENS, "Live Token Board");
        sidebar.addNavItem(CARD_ORDERS, "My Orders & Tracking");
        sidebar.setActiveItem(CARD_MENU);

        // Top Header Bar
        JPanel topBar = new JPanel(new BorderLayout());
        topBar.setBackground(Color.WHITE);
        topBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, ThemeManager.CARD_BORDER),
                BorderFactory.createEmptyBorder(12, 20, 12, 20)
        ));

        headerPageLbl = ThemeManager.createSectionHeader("Explore Campus Menu");
        JPanel rightMeta = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        rightMeta.setOpaque(false);

        walletBadgeLbl = new JLabel();
        walletBadgeLbl.setOpaque(true);
        walletBadgeLbl.setBackground(new Color(0xEC, 0xFD, 0xF5));
        walletBadgeLbl.setForeground(ThemeManager.VEG_GREEN);
        walletBadgeLbl.setFont(ThemeManager.FONT_BODY_BOLD);
        walletBadgeLbl.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
        updateWalletBadge();

        rightMeta.add(walletBadgeLbl);
        topBar.add(headerPageLbl, BorderLayout.WEST);
        topBar.add(rightMeta, BorderLayout.EAST);

        // Panels
        menuPanel = new MenuBrowserPanel(menuService, cartService, this::onCartChanged);
        cartPanel = new CartCheckoutPanel(
                student, menuService, cartService, billingService,
                orderService, receiptService, authService,
                this::onOrderPlaced, this::onCartChanged
        );
        tokenPanel = new TokenDisplayPanel(tokenService);
        ordersPanel = new OrderTrackingPanel(student, orderService, tokenService, receiptService);

        contentArea.setOpaque(false);
        contentArea.setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));
        contentArea.add(menuPanel, CARD_MENU);
        contentArea.add(cartPanel, CARD_CART);
        contentArea.add(tokenPanel, CARD_TOKENS);
        contentArea.add(ordersPanel, CARD_ORDERS);

        JPanel mainWrapper = new JPanel(new BorderLayout());
        mainWrapper.setBackground(ThemeManager.CREAM_BG);
        mainWrapper.add(topBar, BorderLayout.NORTH);
        mainWrapper.add(contentArea, BorderLayout.CENTER);

        add(sidebar, BorderLayout.WEST);
        add(mainWrapper, BorderLayout.CENTER);
    }

    private void navigateTo(String cardKey) {
        cardLayout.show(contentArea, cardKey);
        switch (cardKey) {
            case CARD_MENU -> {
                headerPageLbl.setText("Explore Campus Menu");
                menuPanel.refreshMenu();
            }
            case CARD_CART -> {
                headerPageLbl.setText("Shopping Cart & Checkout");
                cartPanel.refreshCart();
            }
            case CARD_TOKENS -> {
                headerPageLbl.setText("Live Token Display Board");
                tokenPanel.refreshFromDb();
            }
            case CARD_ORDERS -> {
                headerPageLbl.setText("Order History & Tracking");
                ordersPanel.refreshOrders();
            }
            default -> { }
        }
    }

    private void onCartChanged() {
        int count = cartService.getCart().getTotalItemCount();
        sidebar.updateItemText(CARD_CART, "Cart & Checkout (" + count + ")");
        cartPanel.refreshCart();
    }

    private void onOrderPlaced() {
        if (SessionManager.getCurrentUser() instanceof StudentUser refreshed) {
            this.student = refreshed;
            updateWalletBadge();
        }
        menuPanel.refreshMenu();
        tokenPanel.refreshFromDb();
        ordersPanel.refreshOrders();
    }

    private void updateWalletBadge() {
        walletBadgeLbl.setText(String.format("Campus Wallet: %c%.2f",
                AppConstants.CURRENCY_SYMBOL, student.getWalletBalance()));
    }

    private void startBackgroundPoller() {
        threadCoordinator.startTokenPoller(
                tokenService,
                tokens -> tokenPanel.updateTokensOnEdt(tokens),
                AppConstants.POLL_INTERVAL_MS
        );
    }

    private void handleLogout() {
        threadCoordinator.stopTokenPoller();
        cartService.clearCart();
        authService.logout();
        dispose();
        if (onLogoutCallback != null) {
            onLogoutCallback.run();
        }
    }

    private static final class DimensionCompat extends java.awt.Dimension {
        private DimensionCompat(int w, int h) {
            super(w, h);
        }
    }
}
