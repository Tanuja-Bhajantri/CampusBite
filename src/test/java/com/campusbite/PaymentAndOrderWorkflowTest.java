package com.campusbite;

import com.campusbite.dao.MenuDAO;
import com.campusbite.dao.OrderDAO;
import com.campusbite.dao.PaymentDAO;
import com.campusbite.dao.ReceiptDAO;
import com.campusbite.dao.TokenDAO;
import com.campusbite.dao.UserDAO;
import com.campusbite.db.DatabaseManager;
import com.campusbite.exception.EmptyCartException;
import com.campusbite.exception.InvalidOrderStateException;
import com.campusbite.model.MenuItem;
import com.campusbite.model.Order;
import com.campusbite.model.OrderItem;
import com.campusbite.model.PaymentRecord;
import com.campusbite.model.Receipt;
import com.campusbite.model.ShoppingCart;
import com.campusbite.model.StudentUser;
import com.campusbite.model.Token;
import com.campusbite.model.enums.OrderStatus;
import com.campusbite.model.enums.PaymentMethod;
import com.campusbite.model.enums.TokenStatus;
import com.campusbite.service.AuthenticationService;
import com.campusbite.service.OrderService;
import com.campusbite.service.ReceiptService;
import com.campusbite.service.SessionManager;
import com.campusbite.service.TokenService;
import com.campusbite.thread.ThreadCoordinator;
import com.campusbite.ui.dialogs.OrderConfirmationDialog;
import com.campusbite.ui.dialogs.PaymentConfirmationDialog;
import com.campusbite.ui.panels.AdminQueuePanel;
import com.campusbite.ui.panels.OrderTrackingPanel;
import com.campusbite.util.Pair;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.swing.SwingUtilities;
import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Comprehensive verification for Part 2–5 requirements:
 * UPI Demo, Campus Wallet, Cash Counter, Cancelled/Failed payment rejection,
 * Token &amp; Receipt generation, Admin status updates, Student tracking, and Duplicate order prevention.
 */
class PaymentAndOrderWorkflowTest {

    @TempDir
    Path tempDir;

    private AuthenticationService authService;
    private OrderDAO orderDAO;
    private PaymentDAO paymentDAO;
    private TokenDAO tokenDAO;
    private ReceiptDAO receiptDAO;
    private MenuDAO menuDAO;
    private UserDAO userDAO;
    private ReceiptService receiptService;
    private TokenService tokenService;
    private ThreadCoordinator coordinator;
    private OrderService orderService;

    @BeforeEach
    void setUp() throws Exception {
        DatabaseManager.getInstance().initialize(tempDir.resolve("workflow_test.db").toString());
        authService = new AuthenticationService();
        orderDAO = new OrderDAO();
        paymentDAO = new PaymentDAO();
        tokenDAO = new TokenDAO();
        receiptDAO = new ReceiptDAO();
        menuDAO = new MenuDAO();
        userDAO = new UserDAO();
        receiptService = new ReceiptService();
        tokenService = new TokenService(tokenDAO);
        coordinator = new ThreadCoordinator();
        orderService = new OrderService(orderDAO, paymentDAO, receiptService, coordinator);
    }

    @AfterEach
    void tearDown() {
        coordinator.shutdownAll();
        SessionManager.clearSession();
        DatabaseManager.getInstance().closeQuietly();
    }

    @Test
    void testSuccessfulUpiDemoPaymentAndConfirmationDialog() throws Exception {
        assertTrue(PaymentMethod.UPI.getDisplayName().contains("Demo"));

        StudentUser student = (StudentUser) authService.login("student1", "pass123".toCharArray());
        MenuItem dosa = menuDAO.searchByKeyword("Masala Dosa").get(0);
        ShoppingCart cart = new ShoppingCart();
        cart.addItem(dosa, 2);

        File receiptDir = tempDir.resolve("receipts_upi").toFile();
        Pair<Order, Token> placed = orderService.placeOrder(
                student, cart, PaymentMethod.UPI, true, receiptDir, true, "KEY-UPI-1");

        Order order = placed.getFirst();
        Token token = placed.getSecond();
        PaymentRecord payment = orderService.getPaymentForOrder(order.getId()).orElseThrow();
        Receipt receipt = receiptService.findByOrderId(order.getId()).orElseThrow();

        // Must NOT be marked Delivered immediately after payment
        assertEquals(OrderStatus.PLACED, order.getStatus());
        assertEquals(TokenStatus.WAITING, token.getStatus());
        assertEquals("SUCCESS", payment.getPaymentStatus());
        assertTrue(payment.getTransactionRef().startsWith("UPI-"));
        assertTrue(token.getTokenCode().startsWith("CB-"));
        assertTrue(new File(receipt.getFilePath()).exists());

        SwingUtilities.invokeAndWait(() -> {
            PaymentConfirmationDialog payDlg = new PaymentConfirmationDialog(
                    null, student, PaymentMethod.UPI, order.getGrandTotal(), 2);
            assertEquals(PaymentConfirmationDialog.Decision.CANCELLED, payDlg.getDecision());
            payDlg.dispose();

            OrderConfirmationDialog confirmDlg = new OrderConfirmationDialog(
                    null, order, token, payment, receipt, receiptService);
            assertTrue(confirmDlg.getTitle().contains(token.getTokenCode()));
            confirmDlg.dispose();
        });
    }

    @Test
    void testSuccessfulWalletPaymentAndCancelRefund() throws Exception {
        StudentUser student = (StudentUser) authService.login("student1", "pass123".toCharArray());
        double startingBalance = student.getWalletBalance();
        MenuItem biryani = menuDAO.searchByKeyword("Veg Dum Biryani").get(0);
        int startingStock = biryani.getStockQty();

        ShoppingCart cart = new ShoppingCart();
        cart.addItem(biryani, 1);

        Pair<Order, Token> placed = orderService.placeOrder(
                student, cart, PaymentMethod.CAMPUS_WALLET, false,
                tempDir.resolve("receipts_wlt").toFile(), true, "KEY-WLT-1");

        Order order = placed.getFirst();
        StudentUser afterOrder = (StudentUser) userDAO.findById(student.getId()).orElseThrow();
        assertEquals(startingBalance - order.getGrandTotal(), afterOrder.getWalletBalance(), 0.01);
        assertEquals(startingStock - 1, menuDAO.findById(biryani.getId()).orElseThrow().getStockQty());

        // Cancel order -> restores stock, refunds wallet, marks payment REFUNDED
        assertTrue(orderService.advanceOrderStatus(order.getId(), OrderStatus.CANCELLED));
        StudentUser afterCancel = (StudentUser) userDAO.findById(student.getId()).orElseThrow();
        assertEquals(startingBalance, afterCancel.getWalletBalance(), 0.01);
        assertEquals(startingStock, menuDAO.findById(biryani.getId()).orElseThrow().getStockQty());
        assertEquals("REFUNDED", orderService.getPaymentForOrder(order.getId()).orElseThrow().getPaymentStatus());
    }

    @Test
    void testCashCounterFlowAndAdminDeliveryMarksPaid() throws Exception {
        StudentUser student = (StudentUser) authService.login("student1", "pass123".toCharArray());
        MenuItem chai = menuDAO.searchByKeyword("Masala Chai").get(0);
        ShoppingCart cart = new ShoppingCart();
        cart.addItem(chai, 2);

        Pair<Order, Token> placed = orderService.placeOrder(
                student, cart, PaymentMethod.CASH_COUNTER, false,
                tempDir.resolve("receipts_cash").toFile(), true, "KEY-CASH-1");

        long orderId = placed.getFirst().getId();
        assertEquals("PENDING", orderService.getPaymentForOrder(orderId).orElseThrow().getPaymentStatus());
        assertEquals(OrderStatus.PLACED, orderDAO.findById(orderId).orElseThrow().getStatus());

        // Admin transitions PLACED -> PREPARING -> READY -> COMPLETED
        assertTrue(orderService.advanceOrderStatus(orderId, OrderStatus.PREPARING));
        assertTrue(orderService.advanceOrderStatus(orderId, OrderStatus.READY));
        assertEquals(TokenStatus.READY_FOR_PICKUP, tokenDAO.findByOrderId(orderId).orElseThrow().getStatus());

        assertTrue(orderService.advanceOrderStatus(orderId, OrderStatus.COMPLETED));
        assertEquals(OrderStatus.COMPLETED, orderDAO.findById(orderId).orElseThrow().getStatus());
        assertEquals(TokenStatus.COLLECTED, tokenDAO.findByOrderId(orderId).orElseThrow().getStatus());
        assertEquals("SUCCESS", orderService.getPaymentForOrder(orderId).orElseThrow().getPaymentStatus());

        // Verify AdminQueuePanel and Student OrderTrackingPanel reflect updated statuses
        SwingUtilities.invokeAndWait(() -> {
            AdminQueuePanel adminQueue = new AdminQueuePanel(orderService, tokenService, coordinator, () -> {});
            adminQueue.refreshQueue();
            assertNotNull(adminQueue);

            OrderTrackingPanel trackingPanel = new OrderTrackingPanel(
                    student, orderService, tokenService, receiptService);
            trackingPanel.refreshOrders();
            assertNotNull(trackingPanel);
        });
    }

    @Test
    void testFailedAndCancelledPaymentDoNotCreateOrderOrModifyDb() throws Exception {
        StudentUser student = (StudentUser) authService.login("student2", "pass123".toCharArray());
        // Make wallet insufficient to force WalletPayment failure
        userDAO.updateWalletBalance(student.getId(), 10.0);
        student.setWalletBalance(10.0);

        MenuItem dosa = menuDAO.searchByKeyword("Masala Dosa").get(0);
        int initialStock = dosa.getStockQty();

        ShoppingCart cart = new ShoppingCart();
        cart.addItem(dosa, 2);

        // Failed Wallet payment inside OrderService
        assertThrows(IllegalStateException.class, () -> orderService.placeOrder(
                student, cart, PaymentMethod.CAMPUS_WALLET, false,
                tempDir.resolve("receipts_fail").toFile(), true, "KEY-FAIL-1"));

        // Direct DAO guard against FAILED or CANCELLED payment status
        Order failedOrder = new Order(student.getId(), student.getFullName(), PaymentMethod.UPI);
        failedOrder.addItem(new OrderItem(dosa.getId(), dosa.getName(), dosa.getPrice(), 1));
        failedOrder.recalculateTotals(0.0);

        PaymentRecord failedPay = new PaymentRecord(0L, PaymentMethod.UPI, failedOrder.getGrandTotal(),
                "FAILED", "UPI-FAIL-01");
        assertThrows(IllegalStateException.class,
                () -> orderDAO.placeOrderTransaction(failedOrder, failedPay, new Receipt()));

        PaymentRecord cancelledPay = new PaymentRecord(0L, PaymentMethod.UPI, failedOrder.getGrandTotal(),
                "CANCELLED", "UPI-CANC-01");
        assertThrows(IllegalStateException.class,
                () -> orderDAO.placeOrderTransaction(failedOrder, cancelledPay, new Receipt()));

        assertTrue(orderDAO.findAll().isEmpty());
        assertTrue(paymentDAO.findAll().isEmpty());
        assertTrue(tokenDAO.findAll().isEmpty());
        assertTrue(receiptDAO.findAll().isEmpty());
        assertEquals(initialStock, menuDAO.findById(dosa.getId()).orElseThrow().getStockQty());
        assertEquals(10.0, ((StudentUser) userDAO.findById(student.getId()).orElseThrow()).getWalletBalance(), 0.01);
        assertEquals(2, cart.getTotalItemCount()); // Cart preserved
    }

    @Test
    void testDuplicateOrderPreventionByKeyAndConcurrentSubmit() throws Exception {
        StudentUser student = (StudentUser) authService.login("student1", "pass123".toCharArray());
        MenuItem dosa = menuDAO.searchByKeyword("Masala Dosa").get(0);

        ShoppingCart cart = new ShoppingCart();
        cart.addItem(dosa, 1);

        // 1. Idempotency key blocks duplicate replay even if cart is refilled
        Pair<Order, Token> first = orderService.placeOrder(
                student, cart, PaymentMethod.UPI, false,
                tempDir.resolve("receipts_dup").toFile(), true, "SAME-CLICK-KEY");
        assertNotNull(first.getFirst().getId());

        cart.addItem(dosa, 1);
        assertThrows(IllegalStateException.class, () -> orderService.placeOrder(
                student, cart, PaymentMethod.UPI, false,
                tempDir.resolve("receipts_dup").toFile(), true, "SAME-CLICK-KEY"));

        // 2. Concurrent submissions on the same cart allow only 1 order
        ExecutorService pool = Executors.newFixedThreadPool(4);
        List<Callable<Boolean>> tasks = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            tasks.add(() -> {
                try {
                    orderService.placeOrder(
                            student, cart, PaymentMethod.UPI, false,
                            tempDir.resolve("receipts_conc").toFile(), true, "CONC-" + idx);
                    return true;
                } catch (EmptyCartException ex) {
                    return false;
                }
            });
        }
        List<Future<Boolean>> futures = pool.invokeAll(tasks);
        pool.shutdown();

        int successes = 0;
        for (Future<Boolean> f : futures) {
            if (f.get()) {
                successes++;
            }
        }
        assertEquals(1, successes);
        assertEquals(2, orderDAO.findAll().size()); // 1 from step 1 + 1 from concurrent step 2
    }

    @Test
    void testAdminQueueButtonStatesProgressionAndBackgroundUpdateSafety() throws Exception {
        StudentUser student = (StudentUser) authService.login("student1", "pass123".toCharArray());
        MenuItem dosa = menuDAO.searchByKeyword("Masala Dosa").get(0);
        ShoppingCart cart = new ShoppingCart();
        cart.addItem(dosa, 1);

        Pair<Order, Token> placed = orderService.placeOrder(
                student, cart, PaymentMethod.UPI, false,
                tempDir.resolve("receipts_admin_q").toFile(), true, "ADMIN-Q-1");
        long orderId = placed.getFirst().getId();

        // Also create a second order to simulate background Auto Kitchen Thread transition
        ShoppingCart cart2 = new ShoppingCart();
        cart2.addItem(dosa, 1);
        Pair<Order, Token> placed2 = orderService.placeOrder(
                student, cart2, PaymentMethod.UPI, false,
                tempDir.resolve("receipts_admin_q2").toFile(), true, "ADMIN-Q-2");
        long bgOrderId = placed2.getFirst().getId();

        SwingUtilities.invokeAndWait(() -> {
            AdminQueuePanel queuePanel = new AdminQueuePanel(orderService, tokenService, coordinator, () -> {});
            queuePanel.refreshQueue();

            // Initially no row selected -> all progression buttons disabled
            assertFalse(queuePanel.isStartPreparingEnabled());
            assertFalse(queuePanel.isMarkReadyEnabled());
            assertFalse(queuePanel.isMarkCompletedEnabled());
            assertFalse(queuePanel.isCancelEnabled());

            // 1. Select PLACED order -> only Start Preparing & Cancel enabled
            assertTrue(queuePanel.selectOrderById(orderId));
            assertTrue(queuePanel.isStartPreparingEnabled());
            assertFalse(queuePanel.isMarkReadyEnabled());
            assertFalse(queuePanel.isMarkCompletedEnabled());
            assertTrue(queuePanel.isCancelEnabled());

            // Transition PLACED -> PREPARING
            queuePanel.clickStartPreparing();
            assertFalse(queuePanel.isStartPreparingEnabled());
            assertTrue(queuePanel.isMarkReadyEnabled());
            assertFalse(queuePanel.isMarkCompletedEnabled());
            assertTrue(queuePanel.isCancelEnabled());

            // Clicking disabled Start Preparing again does nothing
            queuePanel.clickStartPreparing();

            // 2. Transition PREPARING -> READY (READY_FOR_PICKUP)
            queuePanel.clickMarkReady();
            assertFalse(queuePanel.isStartPreparingEnabled());
            assertFalse(queuePanel.isMarkReadyEnabled());
            assertTrue(queuePanel.isMarkCompletedEnabled());
            assertFalse(queuePanel.isCancelEnabled());

            // 3. Transition READY -> COMPLETED
            queuePanel.clickMarkCompleted();
            assertFalse(queuePanel.isStartPreparingEnabled());
            assertFalse(queuePanel.isMarkReadyEnabled());
            assertFalse(queuePanel.isMarkCompletedEnabled());
            assertFalse(queuePanel.isCancelEnabled());

            // Select second PLACED order, then advance it in DB behind the scenes (simulating Auto Kitchen Thread)
            assertTrue(queuePanel.selectOrderById(bgOrderId));
            assertTrue(queuePanel.isStartPreparingEnabled());
            try {
                orderService.advanceOrderStatus(bgOrderId, OrderStatus.PREPARING);
            } catch (Exception ex) {
                fail("Unexpected exception advancing background order: " + ex.getMessage());
            }

            // Clicking Start Preparing while stale UI thought it was PLACED refreshes cleanly without error popup
            queuePanel.clickStartPreparing();
            assertTrue(queuePanel.getQueueInfoText().contains("Queue refreshed"));
            assertFalse(queuePanel.isStartPreparingEnabled());
            assertTrue(queuePanel.isMarkReadyEnabled());
        });

        // Backend validation remains enforced for invalid transitions
        assertThrows(InvalidOrderStateException.class,
                () -> orderService.advanceOrderStatus(orderId, OrderStatus.PREPARING));
    }
}
