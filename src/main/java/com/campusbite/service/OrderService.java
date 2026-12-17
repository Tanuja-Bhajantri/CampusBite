package com.campusbite.service;

import com.campusbite.config.AppConstants;
import com.campusbite.config.SecurityConstants;
import com.campusbite.dao.OrderDAO;
import com.campusbite.dao.PaymentDAO;
import com.campusbite.exception.DatabaseOperationException;
import com.campusbite.exception.EmptyCartException;
import com.campusbite.exception.InvalidOrderStateException;
import com.campusbite.exception.ReceiptIOException;
import com.campusbite.model.CartItem;
import com.campusbite.model.Order;
import com.campusbite.model.OrderItem;
import com.campusbite.model.PaymentRecord;
import com.campusbite.model.Receipt;
import com.campusbite.model.ShoppingCart;
import com.campusbite.model.StudentUser;
import com.campusbite.model.Token;
import com.campusbite.model.enums.OrderStatus;
import com.campusbite.model.enums.PaymentMethod;
import com.campusbite.service.payment.PaymentFactory;
import com.campusbite.service.payment.PaymentStrategy;
import com.campusbite.thread.ThreadCoordinator;
import com.campusbite.util.Pair;

import java.io.File;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Coordinates order validation, polymorphic payment processing, transactional checkout,
 * receipt persistence, duplicate-submission prevention, and kitchen queue dispatch.
 *
 * <p>Demonstrates Module 3 exception handling: {@code try}, {@code catch}, multiple catch clauses,
 * nested {@code try} statements, {@code throw}/{@code throws}, and {@code finally}.
 */
public class OrderService {

    private final OrderDAO orderDAO;
    private final PaymentDAO paymentDAO;
    private final ReceiptService receiptService;
    private final ThreadCoordinator threadCoordinator;
    private final Set<String> processedCheckoutKeys = ConcurrentHashMap.newKeySet();

    public OrderService() {
        this(new OrderDAO(), new PaymentDAO(), new ReceiptService(), new ThreadCoordinator());
    }

    public OrderService(OrderDAO orderDAO, ReceiptService receiptService, ThreadCoordinator threadCoordinator) {
        this(orderDAO, new PaymentDAO(), receiptService, threadCoordinator);
    }

    public OrderService(OrderDAO orderDAO, PaymentDAO paymentDAO,
                        ReceiptService receiptService, ThreadCoordinator threadCoordinator) {
        this.orderDAO = orderDAO;
        this.paymentDAO = paymentDAO;
        this.receiptService = receiptService;
        this.threadCoordinator = threadCoordinator;
    }

    public Pair<Order, Token> placeOrder(StudentUser student, ShoppingCart cart,
                                        PaymentMethod paymentMethod, boolean applyStudentDiscount)
            throws EmptyCartException, DatabaseOperationException {
        return placeOrder(student, cart, paymentMethod, applyStudentDiscount, new File(AppConstants.RECEIPTS_DIR), false);
    }

    public Pair<Order, Token> placeOrder(StudentUser student, ShoppingCart cart,
                                        PaymentMethod paymentMethod, boolean applyStudentDiscount,
                                        File receiptDirectory, boolean waitForReceiptThread)
            throws EmptyCartException, DatabaseOperationException {
        return placeOrder(student, cart, paymentMethod, applyStudentDiscount,
                receiptDirectory, waitForReceiptThread, null);
    }

    /**
     * Places an order atomically inside a JDBC transaction, preventing duplicate orders
     * via both {@code synchronized (cart)} locking and an optional {@code checkoutRequestKey}.
     *
     * @param waitForReceiptThread if true, waits via {@code join()} for background receipt file creation
     * @param checkoutRequestKey   optional per-checkout idempotency key to prevent duplicate submissions
     */
    public Pair<Order, Token> placeOrder(StudentUser student, ShoppingCart cart,
                                        PaymentMethod paymentMethod, boolean applyStudentDiscount,
                                        File receiptDirectory, boolean waitForReceiptThread,
                                        String checkoutRequestKey)
            throws EmptyCartException, DatabaseOperationException {
        if (student == null || student.getId() == null) {
            throw new IllegalArgumentException("Authenticated student account is required.");
        }
        if (cart == null) {
            throw new EmptyCartException("Cannot place order: your shopping cart is empty.");
        }
        if (checkoutRequestKey != null && !checkoutRequestKey.isBlank()
                && !processedCheckoutKeys.add(checkoutRequestKey)) {
            throw new IllegalStateException("Duplicate checkout detected. This order has already been submitted.");
        }

        boolean orderCommitted = false;
        synchronized (cart) {
            if (cart.isEmpty()) {
                if (checkoutRequestKey != null && !checkoutRequestKey.isBlank()) {
                    processedCheckoutKeys.remove(checkoutRequestKey);
                }
                throw new EmptyCartException("Cannot place order: your shopping cart is empty.");
            }

            Order order = new Order(student.getId(), student.getFullName(), paymentMethod);
            for (CartItem cartItem : cart.getItemsAsList()) {
                order.addItem(OrderItem.fromCartItem(cartItem));
            }
            double discountRate = applyStudentDiscount ? student.getDiscountRate() : 0.0;
            order.recalculateTotals(discountRate);

            // Runtime polymorphism via PaymentStrategy
            PaymentStrategy strategy = PaymentFactory.create(paymentMethod);
            PaymentRecord payment = strategy.pay(student, order.getGrandTotal());
            if ("FAILED".equalsIgnoreCase(payment.getPaymentStatus())
                    || "CANCELLED".equalsIgnoreCase(payment.getPaymentStatus())) {
                throw new IllegalStateException("Payment did not succeed (" + payment.getPaymentStatus() + ").");
            }

            Receipt receipt = new Receipt();
            Thread receiptThread = null;

            // Outer try: transactional DB commit + multiple catch clauses
            try {
                Pair<Order, Token> placed = orderDAO.placeOrderTransaction(order, payment, receipt);
                orderCommitted = true;
                Order savedOrder = placed.getFirst();
                Token token = placed.getSecond();

                String formattedText = receiptService.buildReceiptText(savedOrder, token);
                receipt.setReceiptText(formattedText);
                if (receipt.getReceiptNumber() == null) {
                    receipt.setReceiptNumber(SecurityConstants.RECEIPT_PREFIX + "-"
                            + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-"
                            + String.format("%03d", token.getSequenceNo()));
                }

                // Inner nested try: background receipt file export should never roll back a committed order
                try {
                    receiptThread = threadCoordinator.launchBackgroundReceiptWriter(
                            receiptService, receipt, receiptDirectory);
                    if (waitForReceiptThread) {
                        receiptThread.join(3000);
                    }
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                } catch (RuntimeException ioWarn) {
                    // Non-fatal receipt warning logged without failing committed order
                    System.err.println("Warning: background receipt scheduling issue: " + ioWarn.getMessage());
                }

                // Enqueue into synchronized kitchen queue if kitchen simulation is active
                threadCoordinator.getKitchenQueue().enqueue(savedOrder);
                cart.clear();
                return placed;

            } catch (IllegalArgumentException | IllegalStateException validationEx) {
                throw validationEx;
            } catch (DatabaseOperationException dbEx) {
                throw dbEx;
            } finally {
                if (!orderCommitted && checkoutRequestKey != null && !checkoutRequestKey.isBlank()) {
                    // Allow retry only if the transaction did NOT commit
                    processedCheckoutKeys.remove(checkoutRequestKey);
                }
                if (waitForReceiptThread && receiptThread != null && receiptThread.isAlive()) {
                    try {
                        receiptThread.join(1000);
                    } catch (InterruptedException ignored) {
                        Thread.currentThread().interrupt();
                    }
                }
            }
        }
    }

    /**
     * Demonstrates multiple catch clauses when exporting and re-verifying a receipt by order ID.
     */
    public String exportAndVerifyReceipt(long orderId, File directory)
            throws DatabaseOperationException, ReceiptIOException {
        try {
            Optional<Receipt> receiptOpt = receiptService.findByOrderId(orderId);
            Receipt receipt = receiptOpt.orElseThrow(
                    () -> new IllegalArgumentException("No receipt found for order ID: " + orderId));
            File saved = receiptService.saveReceiptBuffered(receipt, directory);
            receiptService.updateReceiptFilePath(receipt);
            return receiptService.readReceiptBuffered(saved);
        } catch (DatabaseOperationException | ReceiptIOException ex) {
            throw ex;
        } catch (IllegalArgumentException ex) {
            throw new ReceiptIOException("Invalid export request: " + ex.getMessage(), ex);
        }
    }

    public Optional<Order> findOrderById(long orderId) throws DatabaseOperationException {
        return orderDAO.findById(orderId);
    }

    public List<Order> getOrdersForStudent(long studentId) throws DatabaseOperationException {
        return orderDAO.findByStudentId(studentId);
    }

    public List<Order> getAllOrders() throws DatabaseOperationException {
        return orderDAO.findAll();
    }

    public List<Order> getOrdersByStatus(OrderStatus status) throws DatabaseOperationException {
        return orderDAO.findByStatus(status);
    }

    public boolean advanceOrderStatus(long orderId, OrderStatus nextStatus)
            throws DatabaseOperationException, InvalidOrderStateException {
        return orderDAO.updateOrderStatus(orderId, nextStatus);
    }

    public Optional<PaymentRecord> getPaymentForOrder(long orderId) throws DatabaseOperationException {
        return paymentDAO.findByOrderId(orderId);
    }

    public Map<Long, PaymentRecord> getAllPaymentsByOrderId() throws DatabaseOperationException {
        Map<Long, PaymentRecord> byOrder = new HashMap<>();
        for (PaymentRecord record : paymentDAO.findAll()) {
            byOrder.put(record.getOrderId(), record);
        }
        return byOrder;
    }
}
