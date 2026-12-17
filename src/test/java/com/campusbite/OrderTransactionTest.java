package com.campusbite;

import com.campusbite.dao.MenuDAO;
import com.campusbite.dao.OrderDAO;
import com.campusbite.dao.PaymentDAO;
import com.campusbite.dao.ReceiptDAO;
import com.campusbite.dao.TokenDAO;
import com.campusbite.dao.UserDAO;
import com.campusbite.db.DatabaseManager;
import com.campusbite.exception.DatabaseOperationException;
import com.campusbite.exception.InsufficientStockException;
import com.campusbite.exception.InvalidOrderStateException;
import com.campusbite.model.MenuItem;
import com.campusbite.model.Order;
import com.campusbite.model.OrderItem;
import com.campusbite.model.PaymentRecord;
import com.campusbite.model.Receipt;
import com.campusbite.model.StudentUser;
import com.campusbite.model.Token;
import com.campusbite.model.enums.OrderStatus;
import com.campusbite.model.enums.PaymentMethod;
import com.campusbite.model.enums.TokenStatus;
import com.campusbite.util.Pair;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests JDBC transactional order placement, billing, token generation,
 * stock/wallet deduction, rollback on failure, and persistence across restart.
 */
class OrderTransactionTest {

    @TempDir
    Path tempDir;

    private String dbPath;
    private UserDAO userDAO;
    private MenuDAO menuDAO;
    private OrderDAO orderDAO;
    private PaymentDAO paymentDAO;
    private TokenDAO tokenDAO;
    private ReceiptDAO receiptDAO;

    @BeforeEach
    void setUp() throws DatabaseOperationException {
        dbPath = tempDir.resolve("order_tx_test.db").toString();
        DatabaseManager.getInstance().initialize(dbPath);
        userDAO = new UserDAO();
        menuDAO = new MenuDAO();
        orderDAO = new OrderDAO();
        paymentDAO = new PaymentDAO();
        tokenDAO = new TokenDAO();
        receiptDAO = new ReceiptDAO();
    }

    @AfterEach
    void tearDown() {
        DatabaseManager.getInstance().closeQuietly();
    }

    @Test
    void testPlaceOrderTransactionAndRestartPersistence() throws DatabaseOperationException, InvalidOrderStateException {
        StudentUser student = (StudentUser) userDAO.findByUsername("student1").orElseThrow();
        MenuItem dosa = menuDAO.searchByKeyword("Masala Dosa").get(0);
        int initialStock = dosa.getStockQty();
        double initialWallet = student.getWalletBalance();

        Order order = new Order(student.getId(), student.getFullName(), PaymentMethod.CAMPUS_WALLET);
        order.addItem(new OrderItem(dosa.getId(), dosa.getName(), dosa.getPrice(), 2));
        order.recalculateTotals(student.getDiscountRate());

        PaymentRecord payment = new PaymentRecord(0L, PaymentMethod.CAMPUS_WALLET,
                order.getGrandTotal(), "SUCCESS", "TXN-TEST-001");
        Receipt receipt = new Receipt();

        Pair<Order, Token> result = orderDAO.placeOrderTransaction(order, payment, receipt);
        Order placed = result.getFirst();
        Token token = result.getSecond();

        assertNotNull(placed.getId());
        assertTrue(token.getTokenCode().endsWith("-001"));

        // Verify stock and wallet deducted
        MenuItem updatedDosa = menuDAO.findById(dosa.getId()).orElseThrow();
        assertEquals(initialStock - 2, updatedDosa.getStockQty());

        StudentUser updatedStudent = (StudentUser) userDAO.findById(student.getId()).orElseThrow();
        assertEquals(initialWallet - placed.getGrandTotal(), updatedStudent.getWalletBalance(), 0.01);

        // Verify payment, token, and receipt tables persisted
        assertTrue(paymentDAO.findByOrderId(placed.getId()).isPresent());
        assertTrue(tokenDAO.findByOrderId(placed.getId()).isPresent());
        assertTrue(receiptDAO.findByOrderId(placed.getId()).isPresent());

        // Advance order status -> token status sync
        assertTrue(orderDAO.updateOrderStatus(placed.getId(), OrderStatus.PREPARING));
        assertTrue(orderDAO.updateOrderStatus(placed.getId(), OrderStatus.READY));

        // Simulate restart & confirm persisted state
        DatabaseManager.getInstance().closeQuietly();
        DatabaseManager.getInstance().initialize(dbPath);

        Order reloadedOrder = orderDAO.findById(placed.getId()).orElseThrow();
        assertEquals(OrderStatus.READY, reloadedOrder.getStatus());
        assertEquals(1, reloadedOrder.getItems().size());
        assertEquals(TokenStatus.READY_FOR_PICKUP,
                tokenDAO.findByOrderId(placed.getId()).orElseThrow().getStatus());
    }

    @Test
    void testRollbackWhenStockInsufficient() throws DatabaseOperationException {
        StudentUser student = (StudentUser) userDAO.findByUsername("student2").orElseThrow();
        MenuItem biryani = menuDAO.searchByKeyword("Veg Dum Biryani").get(0);
        int initialStock = biryani.getStockQty();
        double initialWallet = student.getWalletBalance();

        Order badOrder = new Order(student.getId(), student.getFullName(), PaymentMethod.CAMPUS_WALLET);
        badOrder.addItem(new OrderItem(biryani.getId(), biryani.getName(), biryani.getPrice(), 999));
        badOrder.recalculateTotals(student.getDiscountRate());

        PaymentRecord payment = new PaymentRecord(0L, PaymentMethod.CAMPUS_WALLET,
                badOrder.getGrandTotal(), "SUCCESS", "TXN-FAIL-001");

        assertThrows(InsufficientStockException.class,
                () -> orderDAO.placeOrderTransaction(badOrder, payment, new Receipt()));

        // Verify full rollback: no orders, no payments, no tokens, stock & wallet unchanged
        assertTrue(orderDAO.findAll().isEmpty());
        assertTrue(paymentDAO.findAll().isEmpty());
        assertTrue(tokenDAO.findAll().isEmpty());
        assertEquals(initialStock, menuDAO.findById(biryani.getId()).orElseThrow().getStockQty());
        assertEquals(initialWallet, ((StudentUser) userDAO.findById(student.getId()).orElseThrow()).getWalletBalance(), 0.01);
    }

    @Test
    void testCancelOrderRestoresStock() throws DatabaseOperationException, InvalidOrderStateException {
        StudentUser student = (StudentUser) userDAO.findByUsername("student1").orElseThrow();
        MenuItem chai = menuDAO.searchByKeyword("Masala Chai").get(0);
        int initialStock = chai.getStockQty();

        Order order = new Order(student.getId(), student.getFullName(), PaymentMethod.UPI);
        order.addItem(new OrderItem(chai.getId(), chai.getName(), chai.getPrice(), 3));
        order.recalculateTotals(0.0);

        PaymentRecord payment = new PaymentRecord(0L, PaymentMethod.UPI,
                order.getGrandTotal(), "SUCCESS", "UPI-TEST-901");
        Pair<Order, Token> placed = orderDAO.placeOrderTransaction(order, payment, new Receipt());

        assertEquals(initialStock - 3, menuDAO.findById(chai.getId()).orElseThrow().getStockQty());

        assertTrue(orderDAO.updateOrderStatus(placed.getFirst().getId(), OrderStatus.CANCELLED));
        assertEquals(initialStock, menuDAO.findById(chai.getId()).orElseThrow().getStockQty());
        assertEquals(TokenStatus.EXPIRED,
                tokenDAO.findByOrderId(placed.getFirst().getId()).orElseThrow().getStatus());
    }
}
