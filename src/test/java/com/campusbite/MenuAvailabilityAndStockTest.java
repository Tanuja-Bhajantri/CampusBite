package com.campusbite;

import com.campusbite.dao.MenuDAO;
import com.campusbite.dao.OrderDAO;
import com.campusbite.db.DatabaseManager;
import com.campusbite.exception.DuplicateMenuItemException;
import com.campusbite.exception.InsufficientStockException;
import com.campusbite.model.MenuItem;
import com.campusbite.model.Order;
import com.campusbite.model.OrderItem;
import com.campusbite.model.PaymentRecord;
import com.campusbite.model.Receipt;
import com.campusbite.model.ShoppingCart;
import com.campusbite.model.StudentUser;
import com.campusbite.model.Token;
import com.campusbite.model.enums.MenuCategory;
import com.campusbite.model.enums.PaymentMethod;
import com.campusbite.service.AuthenticationService;
import com.campusbite.service.CartService;
import com.campusbite.service.MenuService;
import com.campusbite.service.OrderService;
import com.campusbite.service.ReceiptService;
import com.campusbite.service.SessionManager;
import com.campusbite.thread.ThreadCoordinator;
import com.campusbite.ui.components.FoodItemCard;
import com.campusbite.ui.panels.MenuBrowserPanel;
import com.campusbite.util.Pair;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.swing.SwingUtilities;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies expanded 17-item campus menu, availability rules, UI Sold Out badges,
 * auto Sold Out on zero stock, overselling prevention, restock recovery, and idempotent migration.
 */
class MenuAvailabilityAndStockTest {

    @TempDir
    Path tempDir;

    private MenuDAO menuDAO;
    private OrderDAO orderDAO;
    private MenuService menuService;
    private AuthenticationService authService;
    private ThreadCoordinator coordinator;
    private OrderService orderService;

    @BeforeEach
    void setUp() throws Exception {
        DatabaseManager.getInstance().initialize(tempDir.resolve("menu_avail_test.db").toString());
        menuDAO = new MenuDAO();
        orderDAO = new OrderDAO();
        menuService = new MenuService(menuDAO);
        authService = new AuthenticationService();
        coordinator = new ThreadCoordinator();
        orderService = new OrderService(orderDAO, new ReceiptService(), coordinator);
    }

    @AfterEach
    void tearDown() {
        coordinator.shutdownAll();
        SessionManager.clearSession();
        DatabaseManager.getInstance().closeQuietly();
    }

    @Test
    void testAllRequestedFoodItemsAndInitialAvailabilityFlags() throws Exception {
        List<MenuItem> all = menuService.getAllMenuItems();
        Map<String, MenuItem> byName = all.stream()
                .collect(Collectors.toMap(MenuItem::getName, mi -> mi));

        Map<String, Double> expectedPrices = Map.ofEntries(
                Map.entry("Idli", 30.0),
                Map.entry("Vada", 25.0),
                Map.entry("Masala Dosa", 60.0),
                Map.entry("Plain Dosa", 45.0),
                Map.entry("Set Dosa", 50.0),
                Map.entry("Veg Fried Rice", 90.0),
                Map.entry("Jeera Rice", 80.0),
                Map.entry("Paneer Butter Masala", 120.0),
                Map.entry("Chapati", 15.0),
                Map.entry("Samosa", 20.0),
                Map.entry("Veg Puff", 25.0),
                Map.entry("Sandwich", 50.0),
                Map.entry("French Fries", 60.0),
                Map.entry("Tea", 15.0),
                Map.entry("Coffee", 20.0),
                Map.entry("Fresh Lime Juice", 35.0),
                Map.entry("Badam Milk", 35.0)
        );

        Set<String> expectedUnavailable = Set.of("Veg Puff", "French Fries", "Fresh Lime Juice");

        for (Map.Entry<String, Double> entry : expectedPrices.entrySet()) {
            MenuItem item = byName.get(entry.getKey());
            assertNotNull(item, "Missing menu item: " + entry.getKey());
            assertEquals(entry.getValue(), item.getPrice(), 0.001, "Price mismatch for " + entry.getKey());

            boolean shouldBeAvailable = !expectedUnavailable.contains(entry.getKey());
            assertEquals(shouldBeAvailable, item.isOrderable(),
                    "Unexpected initial availability for " + entry.getKey());
        }

        // Only the 3 specified items should be unavailable initially
        List<MenuItem> unavailable = all.stream().filter(i -> !i.isOrderable()).toList();
        assertEquals(3, unavailable.size());

        // Case-insensitive duplicate menu prevention
        MenuItem dupDosa = new MenuItem(null, "masala dosa", MenuCategory.SOUTH_INDIAN,
                "Dup", 60.0, 10, 5, true, true, "VEG", null);
        assertThrows(DuplicateMenuItemException.class, () -> menuService.addMenuItem(dupDosa));
    }

    @Test
    void testUnavailableItemsBlockedInUiAndCartWhileMasalaDosaWorks() throws Exception {
        CartService cartService = new CartService();

        MenuItem masalaDosa = menuService.searchMenu("Masala Dosa").stream()
                .filter(i -> "Masala Dosa".equals(i.getName())).findFirst().orElseThrow();
        MenuItem vegPuff = menuService.searchMenu("Veg Puff").stream()
                .filter(i -> "Veg Puff".equals(i.getName())).findFirst().orElseThrow();

        // Unavailable item cannot be added to cart
        assertThrows(InsufficientStockException.class, () -> cartService.addItem(vegPuff, 1));

        // Masala Dosa can be added to cart
        cartService.addItem(masalaDosa, 2);
        assertEquals(2, cartService.getItemQuantity(masalaDosa.getId()));

        // Verify UI badges & disabled state on FoodItemCard
        SwingUtilities.invokeAndWait(() -> {
            MenuBrowserPanel panel = new MenuBrowserPanel(menuService, cartService, () -> {});
            FoodItemCard dosaCard = panel.getCardForItem(masalaDosa.getId());
            FoodItemCard puffCard = panel.getCardForItem(vegPuff.getId());

            assertNotNull(dosaCard);
            assertNotNull(puffCard);
            assertEquals("Available", dosaCard.getAvailabilityBadgeText());
            assertTrue(dosaCard.isPlusEnabled());
            assertEquals("Sold Out", puffCard.getAvailabilityBadgeText());
            assertFalse(puffCard.isPlusEnabled());
        });
    }

    @Test
    void testZeroStockMarksSoldOutPreventsOversellAndRestockReEnables() throws Exception {
        StudentUser student = (StudentUser) authService.login("student1", "pass123".toCharArray());
        MenuItem vegPuff = menuService.searchMenu("Veg Puff").stream()
                .filter(i -> "Veg Puff".equals(i.getName())).findFirst().orElseThrow();

        // Cannot order unavailable item directly at DAO level
        Order unavailableOrder = new Order(student.getId(), student.getFullName(), PaymentMethod.UPI);
        unavailableOrder.addItem(new OrderItem(vegPuff.getId(), vegPuff.getName(), vegPuff.getPrice(), 1));
        unavailableOrder.recalculateTotals(0.0);
        PaymentRecord pay1 = new PaymentRecord(0L, PaymentMethod.UPI, unavailableOrder.getGrandTotal(), "SUCCESS", "UPI-UNAV-1");
        assertThrows(InsufficientStockException.class,
                () -> orderDAO.placeOrderTransaction(unavailableOrder, pay1, new Receipt()));

        // Restock Veg Puff (+3) -> automatically becomes Available again!
        assertTrue(menuService.restockItem(vegPuff.getId(), 3));
        MenuItem restockedPuff = menuDAO.findById(vegPuff.getId()).orElseThrow();
        assertEquals(3, restockedPuff.getStockQty());
        assertTrue(restockedPuff.isOrderable());

        // Overselling (4 when stock is 3) is blocked & rolled back
        ShoppingCart overCart = new ShoppingCart();
        assertThrows(InsufficientStockException.class, () -> overCart.addItem(restockedPuff, 4));

        // Ordering exact remaining stock (3) succeeds and automatically marks item Sold Out (stock=0, is_available=false)
        ShoppingCart validCart = new ShoppingCart();
        validCart.addItem(restockedPuff, 3);
        Pair<Order, Token> placed = orderService.placeOrder(
                student, validCart, PaymentMethod.UPI, false,
                tempDir.resolve("receipts_soldout").toFile(), true);
        assertNotNull(placed.getFirst().getId());

        MenuItem depleted = menuDAO.findById(vegPuff.getId()).orElseThrow();
        assertEquals(0, depleted.getStockQty());
        assertFalse(Boolean.TRUE.equals(depleted.getAvailable()));
        assertFalse(depleted.isOrderable());
    }

    @Test
    void testLegacyDatabaseMigratesSafelyWithoutDeletingExistingRows() throws Exception {
        DatabaseManager.getInstance().closeQuietly();
        String legacyDb = tempDir.resolve("legacy.db").toString();

        // Create a legacy menu_items table with old CHECK constraint and existing Masala Dosa row
        try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + legacyDb);
             Statement st = c.createStatement()) {
            st.execute("""
                    CREATE TABLE menu_items (
                        item_id INTEGER PRIMARY KEY AUTOINCREMENT,
                        name TEXT NOT NULL UNIQUE,
                        category TEXT NOT NULL CHECK (category IN ('BREAKFAST', 'LUNCH', 'SNACKS', 'BEVERAGES', 'COMBO')),
                        description TEXT,
                        price REAL NOT NULL CHECK (price > 0),
                        stock_qty INTEGER NOT NULL DEFAULT 0 CHECK (stock_qty >= 0),
                        prep_minutes INTEGER NOT NULL DEFAULT 5 CHECK (prep_minutes > 0),
                        is_veg INTEGER NOT NULL DEFAULT 1 CHECK (is_veg IN (0, 1)),
                        is_available INTEGER NOT NULL DEFAULT 1 CHECK (is_available IN (0, 1)),
                        dietary_tags TEXT,
                        created_at TEXT NOT NULL
                    )
                    """);
            st.execute("""
                    INSERT INTO menu_items (item_id, name, category, description, price, stock_qty, prep_minutes, is_veg, is_available, dietary_tags, created_at)
                    VALUES (99, 'Masala Dosa', 'BREAKFAST', 'Existing custom row', 60.0, 12, 6, 1, 1, 'VEG', '2026-01-01 09:00:00')
                    """);
        }

        // Initializing DatabaseManager migrates constraint and adds missing items while preserving ID 99
        DatabaseManager.getInstance().initialize(legacyDb);
        MenuItem preserved = menuDAO.findById(99L).orElseThrow();
        assertEquals("Masala Dosa", preserved.getName());
        assertEquals(12, preserved.getStockQty());
        assertEquals("Existing custom row", preserved.getDescription());
        assertEquals(26, menuDAO.findAll().size());
    }
}
