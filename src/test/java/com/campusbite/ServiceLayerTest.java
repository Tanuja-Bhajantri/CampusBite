package com.campusbite;

import com.campusbite.db.DatabaseManager;
import com.campusbite.exception.DatabaseOperationException;
import com.campusbite.exception.EmptyCartException;
import com.campusbite.exception.InvalidCredentialsException;
import com.campusbite.model.MenuItem;
import com.campusbite.model.Order;
import com.campusbite.model.StudentUser;
import com.campusbite.model.Token;
import com.campusbite.model.User;
import com.campusbite.model.enums.MenuCategory;
import com.campusbite.model.enums.PaymentMethod;
import com.campusbite.service.AuthenticationService;
import com.campusbite.service.BillingService;
import com.campusbite.service.CartService;
import com.campusbite.service.MenuService;
import com.campusbite.service.OrderService;
import com.campusbite.service.ReceiptService;
import com.campusbite.service.SessionManager;
import com.campusbite.service.TokenService;
import com.campusbite.thread.ThreadCoordinator;
import com.campusbite.util.Pair;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests AuthenticationService, MenuService, CartService (Undo Stack), BillingService,
 * TokenService, and OrderService end-to-end.
 */
class ServiceLayerTest {

    @TempDir
    Path tempDir;

    private AuthenticationService authService;
    private MenuService menuService;
    private CartService cartService;
    private BillingService billingService;
    private TokenService tokenService;
    private OrderService orderService;
    private ThreadCoordinator coordinator;

    @BeforeEach
    void setUp() throws DatabaseOperationException {
        DatabaseManager.getInstance().initialize(tempDir.resolve("services_test.db").toString());
        authService = new AuthenticationService();
        menuService = new MenuService();
        cartService = new CartService();
        billingService = new BillingService();
        tokenService = new TokenService();
        coordinator = new ThreadCoordinator();
        orderService = new OrderService(new com.campusbite.dao.OrderDAO(), new ReceiptService(), coordinator);
    }

    @AfterEach
    void tearDown() {
        coordinator.shutdownAll();
        SessionManager.clearSession();
        DatabaseManager.getInstance().closeQuietly();
    }

    @Test
    void testAuthLoginRegisterAndLogout() throws InvalidCredentialsException, DatabaseOperationException {
        User logged = authService.login("student1", "pass123".toCharArray());
        assertInstanceOf(StudentUser.class, logged);
        assertTrue(SessionManager.isLoggedIn());

        assertThrows(InvalidCredentialsException.class,
                () -> authService.login("student1", "wrong99".toCharArray()));

        StudentUser created = authService.registerStudent(
                "rohan99", "pass123".toCharArray(), "Rohan Verma", "ME202510", "Mechanical");
        assertNotNull(created.getId());

        authService.logout();
        assertFalse(SessionManager.isLoggedIn());
    }

    @Test
    void testMenuServiceSearchAndCartUndoStack() throws DatabaseOperationException, EmptyCartException {
        List<MenuItem> southIndian = menuService.searchMenu(MenuCategory.SOUTH_INDIAN);
        assertEquals(5, southIndian.size());

        List<MenuItem> vegDosa = menuService.searchMenu("masala dosa", MenuCategory.SOUTH_INDIAN, true);
        assertEquals(1, vegDosa.size());

        MenuItem dosa = vegDosa.get(0);
        cartService.addItem(dosa, 2);
        assertEquals(2, cartService.getCart().getTotalItemCount());

        cartService.removeItem(dosa.getId());
        assertTrue(cartService.getCart().isEmpty());

        // Undo stack restores removed item
        cartService.undoLastAction(menuService.getMenuLookupCache());
        assertEquals(2, cartService.getCart().getTotalItemCount());
    }

    @Test
    void testOverloadedBillingAndOrderCheckout() throws Exception {
        assertEquals(105.0, billingService.calculateTotal(100.0), 0.001);
        assertEquals(94.50, billingService.calculateTotal(100.0, 0.10), 0.001);
        assertEquals(99.0, billingService.calculateTotal(100.0, 0.10, 0.10), 0.001);

        StudentUser student = (StudentUser) authService.login("student1", "pass123".toCharArray());
        MenuItem dosa = menuService.searchMenu("Masala Dosa").get(0);
        cartService.addItem(dosa, 2);

        File receiptDir = tempDir.resolve("receipts").toFile();
        Pair<Order, Token> placed = orderService.placeOrder(
                student, cartService.getCart(), PaymentMethod.UPI, true, receiptDir, true);

        assertNotNull(placed.getFirst().getId());
        assertNotNull(placed.getSecond().getTokenCode());
        assertTrue(cartService.getCart().isEmpty());
        assertEquals(1, tokenService.getActiveTokens().size());

        Map<Long, MenuCategory> catMap = new HashMap<>();
        catMap.put(dosa.getId(), dosa.getCategory());
        Map<MenuCategory, Double> rev = billingService.calculateRevenueByCategory(
                orderService.getOrdersForStudent(student.getId()), catMap);
        assertTrue(rev.get(MenuCategory.SOUTH_INDIAN) > 0);
        assertEquals(1, billingService.calculateHourlyOrderCounts(orderService.getAllOrders())[
                Integer.parseInt(placed.getFirst().getCreatedAt().substring(11, 13))]);
    }
}
