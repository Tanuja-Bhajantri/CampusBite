package com.campusbite;

import com.campusbite.dao.MenuDAO;
import com.campusbite.dao.OrderDAO;
import com.campusbite.dao.UserDAO;
import com.campusbite.db.DatabaseManager;
import com.campusbite.model.MenuItem;
import com.campusbite.model.Order;
import com.campusbite.model.OrderItem;
import com.campusbite.model.PaymentRecord;
import com.campusbite.model.Receipt;
import com.campusbite.model.StudentUser;
import com.campusbite.model.Token;
import com.campusbite.model.enums.OrderStatus;
import com.campusbite.model.enums.PaymentMethod;
import com.campusbite.service.OrderService;
import com.campusbite.service.ReceiptService;
import com.campusbite.service.TokenService;
import com.campusbite.thread.ThreadCoordinator;
import com.campusbite.util.Pair;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests multithreading: main thread, concurrent synchronized token generation,
 * KitchenPrepThread (isAlive, join), TokenBoardPoller (MIN_PRIORITY), and background receipt writer.
 */
class MultithreadingAndConcurrencyTest {

    @TempDir
    Path tempDir;

    private ThreadCoordinator coordinator;
    private OrderDAO orderDAO;

    @BeforeEach
    void setUp() throws Exception {
        DatabaseManager.getInstance().initialize(tempDir.resolve("threads_test.db").toString());
        coordinator = new ThreadCoordinator();
        orderDAO = new OrderDAO();
    }

    @AfterEach
    void tearDown() {
        coordinator.shutdownAll();
        DatabaseManager.getInstance().closeQuietly();
    }

    @Test
    void testSynchronizedTokenGenerationAcrossMultipleThreads() throws InterruptedException {
        TokenService tokenService = new TokenService();
        Set<String> generatedTokens = Collections.synchronizedSet(new HashSet<>());
        int threadCount = 5;
        int tokensPerThread = 10;
        List<Thread> workers = new ArrayList<>();

        for (int t = 0; t < threadCount; t++) {
            Thread worker = new Thread(() -> {
                for (int i = 0; i < tokensPerThread; i++) {
                    generatedTokens.add(tokenService.generateThreadSafeTokenCode());
                }
            }, "TokenWorker-" + t);
            workers.add(worker);
            worker.start();
        }

        for (Thread worker : workers) {
            worker.join(3000);
            assertFalse(worker.isAlive());
        }

        assertEquals(threadCount * tokensPerThread, generatedTokens.size());
    }

    @Test
    void testKitchenPrepThreadAndTokenPollerLifecycle() throws Exception {
        StudentUser student = (StudentUser) new UserDAO().findByUsername("student1").orElseThrow();
        MenuItem chai = new MenuDAO().searchByKeyword("Masala Chai").get(0);

        Order order = new Order(student.getId(), student.getFullName(), PaymentMethod.UPI);
        order.addItem(new OrderItem(chai.getId(), chai.getName(), chai.getPrice(), 1));
        order.recalculateTotals(0.0);
        PaymentRecord payment = new PaymentRecord(0L, PaymentMethod.UPI, order.getGrandTotal(), "SUCCESS", "UPI-MT-1");

        Pair<Order, Token> placed = orderDAO.placeOrderTransaction(order, payment, new Receipt());

        // Start KitchenPrepThread and TokenBoardPoller
        CountDownLatch pollerSawTokens = new CountDownLatch(1);
        coordinator.startTokenPoller(new TokenService(), tokens -> {
            if (!tokens.isEmpty()) {
                pollerSawTokens.countDown();
            }
        }, 50L);

        coordinator.startKitchenPrep(orderDAO, 40L);
        assertTrue(coordinator.isKitchenPrepRunning());
        coordinator.getKitchenQueue().enqueue(placed.getFirst());

        assertTrue(pollerSawTokens.await(3, TimeUnit.SECONDS));

        // Poll briefly for background KitchenPrepThread to finish PLACED -> PREPARING -> READY
        long deadline = System.currentTimeMillis() + 3000;
        OrderStatus currentStatus = OrderStatus.PLACED;
        while (System.currentTimeMillis() < deadline && currentStatus != OrderStatus.READY) {
            currentStatus = orderDAO.findById(placed.getFirst().getId()).orElseThrow().getStatus();
            Thread.sleep(40);
        }
        assertEquals(OrderStatus.READY, currentStatus);

        coordinator.shutdownAll();
        assertFalse(coordinator.isKitchenPrepRunning());
        assertFalse(coordinator.getThreadStatusSnapshot().isEmpty());
    }

    @Test
    void testBackgroundReceiptWriterThreadWithJoin() throws Exception {
        StudentUser student = (StudentUser) new UserDAO().findByUsername("student2").orElseThrow();
        MenuItem dosa = new MenuDAO().searchByKeyword("Masala Dosa").get(0);

        OrderService orderService = new OrderService(orderDAO, new ReceiptService(), coordinator);
        com.campusbite.model.ShoppingCart cart = new com.campusbite.model.ShoppingCart();
        cart.addItem(dosa, 1);

        File receiptDir = tempDir.resolve("bg_receipts").toFile();
        Pair<Order, Token> placed = orderService.placeOrder(
                student, cart, PaymentMethod.UPI, false, receiptDir, true);

        Receipt savedReceipt = new ReceiptService().findByOrderId(placed.getFirst().getId()).orElseThrow();
        assertNotNull(savedReceipt.getFilePath());
        File receiptFile = new File(savedReceipt.getFilePath());
        assertTrue(receiptFile.exists());
    }
}
