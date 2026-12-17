package com.campusbite;

import com.campusbite.app.CampusBiteApp;
import com.campusbite.dao.OrderDAO;
import com.campusbite.db.DatabaseManager;
import com.campusbite.model.AdminUser;
import com.campusbite.model.MenuItem;
import com.campusbite.model.Order;
import com.campusbite.model.Receipt;
import com.campusbite.model.StudentUser;
import com.campusbite.model.Token;
import com.campusbite.model.User;
import com.campusbite.model.enums.MenuCategory;
import com.campusbite.model.enums.OrderStatus;
import com.campusbite.model.enums.PaymentMethod;
import com.campusbite.model.enums.UserRole;
import com.campusbite.service.AuthenticationService;
import com.campusbite.service.BillingService;
import com.campusbite.service.CartService;
import com.campusbite.service.MenuService;
import com.campusbite.service.OrderService;
import com.campusbite.service.ReceiptService;
import com.campusbite.service.SessionManager;
import com.campusbite.service.TokenService;
import com.campusbite.thread.ThreadCoordinator;
import com.campusbite.ui.AdminDashboardFrame;
import com.campusbite.ui.LoginFrame;
import com.campusbite.ui.StudentDashboardFrame;
import com.campusbite.ui.ThemeManager;
import com.campusbite.ui.components.FoodItemCard;
import com.campusbite.ui.components.StatusBadgeLabel;
import com.campusbite.ui.model.GenericTableModel;
import com.campusbite.ui.panels.AdminMenuPanel;
import com.campusbite.ui.panels.AdminOverviewPanel;
import com.campusbite.ui.panels.AdminQueuePanel;
import com.campusbite.ui.panels.AdminReportsPanel;
import com.campusbite.ui.panels.CartCheckoutPanel;
import com.campusbite.ui.panels.MenuBrowserPanel;
import com.campusbite.ui.panels.OrderTrackingPanel;
import com.campusbite.ui.panels.TokenDisplayPanel;
import com.campusbite.util.Pair;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.swing.SwingUtilities;
import java.awt.GraphicsEnvironment;
import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests CampusBiteApp CLI parsing, uncaught exception handler, FlatLaf theme init,
 * and reusable Swing UI components.
 */
class Phase5AppAndUiTest {

    @Test
    void testCommandLineArgumentParsing() {
        CampusBiteApp.CliOptions opts = CampusBiteApp.parseArgs(new String[]{
                "--role=admin", "--db=data/custom.db", "--seed-demo", "--oop-demo"
        });
        assertEquals(UserRole.ADMIN, opts.getInitialRole());
        assertEquals("data/custom.db", opts.getDbPath());
        assertTrue(opts.isSeedDemo());
        assertTrue(opts.isOopDemo());
    }

    @Test
    void testUncaughtExceptionHandlerCatchesWorkerFailure() throws InterruptedException {
        AtomicBoolean handled = new AtomicBoolean(false);
        Thread.UncaughtExceptionHandler original = Thread.getDefaultUncaughtExceptionHandler();
        try {
            CampusBiteApp.installUncaughtExceptionHandler();
            Thread.UncaughtExceptionHandler installed = Thread.getDefaultUncaughtExceptionHandler();
            assertNotNull(installed);

            Thread worker = new Thread(() -> {
                throw new RuntimeException("Intentional Phase 5 test exception");
            }, "Phase5UncaughtTest");
            worker.setUncaughtExceptionHandler((t, ex) -> {
                handled.set(true);
                installed.uncaughtException(t, ex);
            });
            worker.start();
            worker.join(3000);
            assertTrue(handled.get());
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(original);
        }
    }

    @Test
    void testReusableSwingComponentsAndTableModel() {
        ThemeManager.applyGlobalTheme();

        MenuItem item = new MenuItem(1L, "Masala Dosa", MenuCategory.BREAKFAST,
                "Crispy dosa", 60.0, 10, 5, true, true, "VEG", null);
        FoodItemCard card = new FoodItemCard(item, true, (mi, q) -> {}, mi -> {});
        assertNotNull(card);

        StatusBadgeLabel badge = StatusBadgeLabel.forOrderStatus(OrderStatus.READY);
        assertEquals("READY FOR PICKUP", badge.getText());

        GenericTableModel<MenuItem> model = new GenericTableModel<>(
                new String[]{"Name", "Price"},
                (row, col) -> col == 0 ? row.getName() : row.getPrice()
        );
        model.setRows(List.of(item));
        assertEquals(1, model.getRowCount());
        assertEquals("Masala Dosa", model.getValueAt(0, 0));
    }

    @Test
    void testAllSwingPanelsAndDashboardsWireToLiveServices(@TempDir Path tempDir) throws Exception {
        DatabaseManager.getInstance().initialize(tempDir.resolve("ui_integration.db").toString());
        ThreadCoordinator coordinator = new ThreadCoordinator();
        try {
            AuthenticationService authService = new AuthenticationService();
            MenuService menuService = new MenuService();
            CartService cartService = new CartService();
            BillingService billingService = new BillingService();
            TokenService tokenService = new TokenService();
            ReceiptService receiptService = new ReceiptService();
            OrderService orderService = new OrderService(new OrderDAO(), receiptService, coordinator);

            // 1. Student Login + Menu + Cart + Checkout + Token + Order Tracking + Receipt
            User stuUser = authService.login("student1", "pass123".toCharArray());
            assertInstanceOf(StudentUser.class, stuUser);
            StudentUser student = (StudentUser) stuUser;

            List<MenuItem> menu = menuService.getAllMenuItems();
            cartService.addItem(menu.get(0), 2);
            Pair<Order, Token> placed = orderService.placeOrder(
                    student, cartService.getCart(), PaymentMethod.CAMPUS_WALLET, true,
                    tempDir.resolve("receipts").toFile(), true);
            assertNotNull(placed.getSecond().getTokenCode());
            Receipt receipt = receiptService.findByOrderId(placed.getFirst().getId()).orElseThrow();
            assertTrue(new File(receipt.getFilePath()).exists());

            // Instantiate all Student & Admin panels cleanly on Swing EDT
            SwingUtilities.invokeAndWait(() -> {
                assertNotNull(new MenuBrowserPanel(menuService, cartService, () -> {}));
                assertNotNull(new CartCheckoutPanel(student, menuService, cartService, billingService,
                        orderService, receiptService, authService, () -> {}, () -> {}));
                assertNotNull(new TokenDisplayPanel(tokenService));
                assertNotNull(new OrderTrackingPanel(student, orderService, tokenService, receiptService));
                assertNotNull(new AdminOverviewPanel(menuService, orderService, tokenService, billingService));
                assertNotNull(new AdminQueuePanel(orderService, tokenService, coordinator, () -> {}));
                assertNotNull(new AdminMenuPanel(menuService, () -> {}));
                assertNotNull(new AdminReportsPanel(orderService, receiptService));
            });

            // 2. Admin Login
            User admUser = authService.login("admin", "admin123".toCharArray());
            assertInstanceOf(AdminUser.class, admUser);
            AdminUser admin = (AdminUser) admUser;

            if (!GraphicsEnvironment.isHeadless()) {
                SwingUtilities.invokeAndWait(() -> {
                    LoginFrame lf = new LoginFrame(UserRole.STUDENT, authService, menuService,
                            billingService, tokenService, receiptService, coordinator);
                    lf.dispose();
                    StudentDashboardFrame sf = new StudentDashboardFrame(student, authService, menuService,
                            cartService, billingService, orderService, tokenService, receiptService,
                            coordinator, () -> {});
                    sf.dispose();
                    AdminDashboardFrame af = new AdminDashboardFrame(admin, authService, menuService,
                            orderService, tokenService, billingService, receiptService,
                            coordinator, () -> {});
                    af.dispose();
                });
            }
        } finally {
            coordinator.shutdownAll();
            SessionManager.clearSession();
            DatabaseManager.getInstance().closeQuietly();
        }
    }

    @Test
    void testMenuPlusMinusButtonsUpdateQuantitySubtotalAndCartTotals(@TempDir Path tempDir) throws Exception {
        DatabaseManager.getInstance().initialize(tempDir.resolve("qty_flow.db").toString());
        ThreadCoordinator coordinator = new ThreadCoordinator();
        try {
            AuthenticationService authService = new AuthenticationService();
            MenuService menuService = new MenuService();
            CartService cartService = new CartService();
            BillingService billingService = new BillingService();
            TokenService tokenService = new TokenService();
            ReceiptService receiptService = new ReceiptService();
            OrderService orderService = new OrderService(new OrderDAO(), receiptService, coordinator);

            StudentUser student = (StudentUser) authService.login("student1", "pass123".toCharArray());
            MenuItem dosa = menuService.searchMenu("Masala Dosa").get(0); // Price 60.0

            // Prevent negative quantities via CartService
            assertThrows(IllegalArgumentException.class, () -> cartService.setItemQuantity(dosa, -1));

            SwingUtilities.invokeAndWait(() -> {
                CartCheckoutPanel checkoutPanel = new CartCheckoutPanel(
                        student, menuService, cartService, billingService,
                        orderService, receiptService, authService, () -> {}, () -> {});
                MenuBrowserPanel menuPanel = new MenuBrowserPanel(
                        menuService, cartService, checkoutPanel::refreshCart);

                FoodItemCard dosaCard = menuPanel.getCardForItem(dosa.getId());
                assertNotNull(dosaCard);
                assertEquals(0, dosaCard.getDisplayedQuantity());

                // Click + twice -> quantity 2, subtotal 120.00, 1 unique cart row
                dosaCard.clickPlus();
                dosaCard.clickPlus();
                assertEquals(2, dosaCard.getDisplayedQuantity());
                assertEquals(2, cartService.getItemQuantity(dosa.getId()));
                assertEquals(1, cartService.getCart().getItemsAsList().size()); // No duplicate entries
                assertTrue(dosaCard.getDisplayedSubtotalText().contains("120.00"));
                assertEquals(120.00, cartService.getCart().calculateSubtotal(), 0.001);
                assertTrue(menuPanel.getLiveSummaryText().contains("Subtotal: ₹120.00"));
                assertTrue(menuPanel.getLiveSummaryText().contains("126.00")); // 120 + 5% GST

                // Click - once -> quantity 1, subtotal 60.00
                dosaCard.clickMinus();
                assertEquals(1, dosaCard.getDisplayedQuantity());
                assertEquals(1, cartService.getItemQuantity(dosa.getId()));
                assertTrue(dosaCard.getDisplayedSubtotalText().contains("60.00"));
                assertEquals(60.00, cartService.getCart().calculateSubtotal(), 0.001);
                assertTrue(menuPanel.getLiveSummaryText().contains("Subtotal: ₹60.00"));

                // Click - again -> quantity 0, item removed cleanly
                dosaCard.clickMinus();
                assertEquals(0, dosaCard.getDisplayedQuantity());
                assertTrue(cartService.getCart().isEmpty());
                assertEquals(0.0, cartService.getCart().calculateSubtotal(), 0.001);

                // Extra - click at 0 stays at 0 safely
                dosaCard.clickMinus();
                assertEquals(0, dosaCard.getDisplayedQuantity());

                // Add back 2 units so checkout uses updated quantity
                dosaCard.clickPlus();
                dosaCard.clickPlus();
                assertEquals(2, cartService.getItemQuantity(dosa.getId()));
            });

            // Checkout uses updated quantity (2 x 60 = 120; 5% student discount = 6; taxable 114; 5% GST = 5.70 -> 119.70)
            Pair<Order, Token> placed = orderService.placeOrder(
                    student, cartService.getCart(), PaymentMethod.UPI, true,
                    tempDir.resolve("receipts").toFile(), true);
            assertEquals(120.00, placed.getFirst().getSubtotal(), 0.001);
            assertEquals(119.70, placed.getFirst().getGrandTotal(), 0.001);
            assertEquals(2, placed.getFirst().getItems().get(0).getQuantity());
        } finally {
            coordinator.shutdownAll();
            SessionManager.clearSession();
            DatabaseManager.getInstance().closeQuietly();
        }
    }

    @Test
    void testResetAndActionButtonsFitWithoutCroppingOnResize(@TempDir Path tempDir) throws Exception {
        DatabaseManager.getInstance().initialize(tempDir.resolve("layout_test.db").toString());
        ThreadCoordinator coordinator = new ThreadCoordinator();
        try {
            AuthenticationService authService = new AuthenticationService();
            MenuService menuService = new MenuService();
            CartService cartService = new CartService();
            BillingService billingService = new BillingService();
            TokenService tokenService = new TokenService();
            ReceiptService receiptService = new ReceiptService();
            OrderService orderService = new OrderService(new OrderDAO(), receiptService, coordinator);

            StudentUser student = (StudentUser) authService.login("student1", "pass123".toCharArray());

            SwingUtilities.invokeAndWait(() -> {
                MenuBrowserPanel menuPanel = new MenuBrowserPanel(menuService, cartService, () -> {});
                CartCheckoutPanel cartPanel = new CartCheckoutPanel(
                        student, menuService, cartService, billingService,
                        orderService, receiptService, authService, () -> {}, () -> {});

                for (int width : new int[]{960, 700}) {
                    menuPanel.setSize(width, 650);
                    layoutRecursively(menuPanel);

                    java.awt.Component filterBar = menuPanel.getComponent(0);
                    javax.swing.JButton resetBtn = findButtonByText((java.awt.Container) filterBar, "Reset");
                    assertNotNull(resetBtn);
                    assertTrue(resetBtn.getWidth() >= resetBtn.getPreferredSize().width,
                            "Reset button cropped in width at container width " + width);
                    assertTrue(resetBtn.getX() + resetBtn.getWidth() <= filterBar.getWidth(),
                            "Reset button overflows right edge at container width " + width);
                    assertTrue(resetBtn.getY() + resetBtn.getHeight() <= filterBar.getHeight(),
                            "Reset button overflows bottom edge at container width " + width);

                    cartPanel.setSize(width, 650);
                    layoutRecursively(cartPanel);
                    for (String label : new String[]{"+1 Qty", "-1 Qty", "Remove", "Clear Cart", "Remove Unavailable"}) {
                        javax.swing.JButton btn = findButtonByText(cartPanel, label);
                        assertNotNull(btn, "Missing button: " + label);
                        assertTrue(btn.getWidth() >= btn.getPreferredSize().width,
                                label + " cropped in width at " + width);
                        assertTrue(btn.getX() + btn.getWidth() <= btn.getParent().getWidth(),
                                label + " overflows right edge at " + width);
                        assertTrue(btn.getY() + btn.getHeight() <= btn.getParent().getHeight(),
                                label + " overflows bottom edge at " + width);
                    }
                }
            });
        } finally {
            coordinator.shutdownAll();
            SessionManager.clearSession();
            DatabaseManager.getInstance().closeQuietly();
        }
    }

    @Test
    void testAdminReportsHeaderAndToolbarDoNotOverlapOrCrop(@TempDir Path tempDir) throws Exception {
        DatabaseManager.getInstance().initialize(tempDir.resolve("reports_layout.db").toString());
        ThreadCoordinator coordinator = new ThreadCoordinator();
        try {
            ReceiptService receiptService = new ReceiptService();
            OrderService orderService = new OrderService(new OrderDAO(), receiptService, coordinator);

            SwingUtilities.invokeAndWait(() -> {
                AdminReportsPanel reportsPanel = new AdminReportsPanel(orderService, receiptService);

                for (int width : new int[]{1000, 720}) {
                    reportsPanel.setSize(width, 650);
                    layoutRecursively(reportsPanel);
                    layoutRecursively(reportsPanel);

                    java.awt.Container topCard = (java.awt.Container) reportsPanel.getComponent(0);
                    java.awt.Component tableCard = reportsPanel.getComponent(1);
                    javax.swing.JLabel heading = findLabelByText(topCard, "Billing Receipts & Sales Export");
                    assertNotNull(heading);

                    // Top card must not overlap bottom table card, and table card must have ample height
                    assertTrue(topCard.getY() + topCard.getHeight() <= tableCard.getY(),
                            "Top toolbar card overlaps table card at width " + width);
                    assertTrue(tableCard.getHeight() >= 350,
                            "Bottom table area cropped at width " + width);

                    java.awt.Rectangle headingInTop = SwingUtilities.convertRectangle(
                            heading.getParent(), heading.getBounds(), topCard);

                    String[] buttonTexts = {
                            "Refresh", "Read File (BufferedInputStream)",
                            "Preview Selected Receipt", "Export Sales CSV"
                    };
                    java.util.List<java.awt.Rectangle> btnRects = new java.util.ArrayList<>();
                    for (String text : buttonTexts) {
                        javax.swing.JButton btn = findButtonByText(topCard, text);
                        assertNotNull(btn, "Missing button: " + text);
                        assertTrue(btn.getWidth() >= btn.getPreferredSize().width,
                                text + " width cropped at width " + width);
                        assertTrue(btn.getHeight() >= btn.getPreferredSize().height,
                                text + " height cropped at width " + width);
                        assertTrue(btn.getX() + btn.getWidth() <= btn.getParent().getWidth(),
                                text + " overflows right edge at width " + width);
                        assertTrue(btn.getY() + btn.getHeight() <= btn.getParent().getHeight(),
                                text + " overflows bottom edge at width " + width);

                        java.awt.Rectangle btnInTop = SwingUtilities.convertRectangle(
                                btn.getParent(), btn.getBounds(), topCard);
                        assertFalse(headingInTop.intersects(btnInTop),
                                "Heading overlaps button " + text + " at width " + width);
                        assertTrue(headingInTop.y + headingInTop.height <= btnInTop.y,
                                "Button " + text + " is not placed below heading row at width " + width);

                        for (java.awt.Rectangle prev : btnRects) {
                            assertFalse(prev.intersects(btnInTop),
                                    "Toolbar buttons overlap at width " + width);
                        }
                        btnRects.add(btnInTop);
                    }
                }
            });
        } finally {
            coordinator.shutdownAll();
            DatabaseManager.getInstance().closeQuietly();
        }
    }

    private javax.swing.JLabel findLabelByText(java.awt.Container root, String text) {
        for (java.awt.Component c : root.getComponents()) {
            if (c instanceof javax.swing.JLabel lbl && text.equals(lbl.getText())) {
                return lbl;
            }
            if (c instanceof java.awt.Container child) {
                javax.swing.JLabel found = findLabelByText(child, text);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private void layoutRecursively(java.awt.Container root) {
        root.doLayout();
        for (java.awt.Component child : root.getComponents()) {
            if (child instanceof java.awt.Container nested) {
                layoutRecursively(nested);
            }
        }
    }

    private javax.swing.JButton findButtonByText(java.awt.Container root, String text) {
        for (java.awt.Component c : root.getComponents()) {
            if (c instanceof javax.swing.JButton btn && text.equals(btn.getText())) {
                return btn;
            }
            if (c instanceof java.awt.Container child) {
                javax.swing.JButton found = findButtonByText(child, text);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }
}
