package com.campusbite.dao;

import com.campusbite.config.SecurityConstants;
import com.campusbite.exception.DatabaseOperationException;
import com.campusbite.exception.InsufficientStockException;
import com.campusbite.exception.InvalidOrderStateException;
import com.campusbite.model.Order;
import com.campusbite.model.OrderItem;
import com.campusbite.model.PaymentRecord;
import com.campusbite.model.Receipt;
import com.campusbite.model.Token;
import com.campusbite.model.enums.OrderStatus;
import com.campusbite.model.enums.PaymentMethod;
import com.campusbite.model.enums.TokenStatus;
import com.campusbite.util.Pair;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC DAO for {@code orders} and {@code order_items}, including atomic transactional
 * order placement, stock deduction, payment recording, and token generation.
 */
public class OrderDAO extends BaseDAO<Order, Long> {

    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final TokenDAO tokenDAO = new TokenDAO();

    /**
     * Executes full order checkout inside a single ACID SQLite JDBC transaction:
     * inserts order + order_items, deducts menu stock, deducts wallet balance (if Campus Wallet),
     * inserts payment record, allocates daily token, and stores receipt.
     */
    public Pair<Order, Token> placeOrderTransaction(Order order, PaymentRecord payment, Receipt receipt)
            throws DatabaseOperationException {
        order.validate();
        if (payment == null) {
            throw new IllegalArgumentException("Payment record is required.");
        }
        if ("FAILED".equalsIgnoreCase(payment.getPaymentStatus())
                || "CANCELLED".equalsIgnoreCase(payment.getPaymentStatus())) {
            throw new IllegalStateException("Cannot place order with payment status: " + payment.getPaymentStatus());
        }
        Connection conn = getConnection();
        try {
            conn.setAutoCommit(false);

            // 1. Insert order header
            long orderId = insertOrderHeader(conn, order);
            order.setId(orderId);

            // 2. Insert order_items and deduct menu_items stock atomically
            for (OrderItem item : order.getItems()) {
                item.setOrderId(orderId);
                insertOrderItem(conn, item);
                deductMenuStockOrThrow(conn, item);
            }

            // 3. Deduct student wallet if paid via CAMPUS_WALLET
            if (order.getPaymentMethod() == PaymentMethod.CAMPUS_WALLET) {
                deductStudentWalletOrThrow(conn, order.getStudentId(), order.getGrandTotal());
            }

            // 4. Validate and save payment record
            payment.setOrderId(orderId);
            payment.validate();
            insertPayment(conn, payment);

            // 5. Generate daily sequential token
            LocalDate today = LocalDate.now();
            int seq = tokenDAO.allocateNextDailySequence(conn, today.toString());
            String tokenCode = TokenDAO.formatTokenCode(today, seq);
            Token token = new Token(orderId, tokenCode, today.toString(), seq);
            insertToken(conn, token);

            // 6. Save receipt record if provided
            if (receipt != null) {
                receipt.setOrderId(orderId);
                if (receipt.getReceiptNumber() == null || receipt.getReceiptNumber().isBlank()) {
                    receipt.setReceiptNumber(SecurityConstants.RECEIPT_PREFIX + "-"
                            + today.format(DateTimeFormatter.BASIC_ISO_DATE) + "-"
                            + String.format("%03d", seq));
                }
                if (receipt.getReceiptText() == null || receipt.getReceiptText().isBlank()) {
                    receipt.setReceiptText(order.formatForReceipt() + "Token     : " + tokenCode + "\n");
                }
                receipt.validate();
                insertReceipt(conn, receipt);
            }

            conn.commit();
            return new Pair<>(order, token);
        } catch (InsufficientStockException stockEx) {
            rollbackQuietly(conn);
            throw stockEx;
        } catch (SQLException | RuntimeException ex) {
            rollbackQuietly(conn);
            if (ex instanceof RuntimeException && !(ex instanceof IllegalArgumentException)) {
                throw new DatabaseOperationException("Order transaction rolled back: " + ex.getMessage(), ex);
            }
            throw new DatabaseOperationException("Order placement failed and rolled back.", ex);
        } finally {
            restoreAutoCommitQuietly(conn);
        }
    }

    /**
     * Updates order status and keeps the associated token status synchronized inside a transaction.
     * If cancelled, restores stock quantities to {@code menu_items}.
     */
    public boolean updateOrderStatus(long orderId, OrderStatus nextStatus)
            throws DatabaseOperationException, InvalidOrderStateException {
        Optional<Order> existingOpt = findById(orderId);
        if (existingOpt.isEmpty()) {
            return false;
        }
        Order order = existingOpt.get();
        order.transitionStatus(nextStatus);

        Connection conn = getConnection();
        try {
            conn.setAutoCommit(false);

            String now = LocalDateTime.now().format(TS);
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE orders SET status = ?, updated_at = ? WHERE order_id = ?")) {
                ps.setString(1, nextStatus.name());
                ps.setString(2, now);
                ps.setLong(3, orderId);
                ps.executeUpdate();
            }

            TokenStatus mappedTokenStatus = mapOrderToTokenStatus(nextStatus);
            String tokenSql = switch (mappedTokenStatus) {
                case READY_FOR_PICKUP -> "UPDATE tokens SET status = ?, ready_at = ? WHERE order_id = ?";
                case COLLECTED -> "UPDATE tokens SET status = ?, collected_at = ? WHERE order_id = ?";
                default -> "UPDATE tokens SET status = ? WHERE order_id = ?";
            };
            try (PreparedStatement ps = conn.prepareStatement(tokenSql)) {
                ps.setString(1, mappedTokenStatus.name());
                if (mappedTokenStatus == TokenStatus.READY_FOR_PICKUP || mappedTokenStatus == TokenStatus.COLLECTED) {
                    ps.setString(2, now);
                    ps.setLong(3, orderId);
                } else {
                    ps.setLong(2, orderId);
                }
                ps.executeUpdate();
            }

            if (nextStatus == OrderStatus.COMPLETED) {
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE payments SET payment_status = 'SUCCESS' WHERE order_id = ? AND payment_status = 'PENDING'")) {
                    ps.setLong(1, orderId);
                    ps.executeUpdate();
                }
            }

            if (nextStatus == OrderStatus.CANCELLED) {
                for (OrderItem item : order.getItems()) {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "UPDATE menu_items SET stock_qty = stock_qty + ?, "
                                    + "is_available = CASE WHEN (stock_qty + ?) > 0 THEN 1 ELSE is_available END "
                                    + "WHERE item_id = ?")) {
                        ps.setInt(1, item.getQuantity());
                        ps.setInt(2, item.getQuantity());
                        ps.setLong(3, item.getMenuItemId());
                        ps.executeUpdate();
                    }
                }
                if (order.getPaymentMethod() == PaymentMethod.CAMPUS_WALLET) {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "UPDATE users SET wallet_balance = wallet_balance + ? WHERE user_id = ? AND role = 'STUDENT'")) {
                        ps.setDouble(1, order.getGrandTotal());
                        ps.setLong(2, order.getStudentId());
                        ps.executeUpdate();
                    }
                }
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE payments SET payment_status = 'REFUNDED' WHERE order_id = ? AND payment_status = 'SUCCESS'")) {
                    ps.setLong(1, orderId);
                    ps.executeUpdate();
                }
            }

            conn.commit();
            return true;
        } catch (SQLException e) {
            rollbackQuietly(conn);
            throw new DatabaseOperationException("Failed to update order status for order #" + orderId, e);
        } finally {
            restoreAutoCommitQuietly(conn);
        }
    }

    @Override
    public Optional<Order> findById(Long id) throws DatabaseOperationException {
        String sql = """
                SELECT o.*, u.full_name AS student_name
                FROM orders o
                JOIN users u ON o.student_id = u.user_id
                WHERE o.order_id = ?
                """;
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                Order order = mapOrderRow(rs);
                order.setItems(findOrderItems(order.getId()));
                return Optional.of(order);
            }
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to find order ID: " + id, e);
        }
    }

    @Override
    public List<Order> findAll() throws DatabaseOperationException {
        String sql = """
                SELECT o.*, u.full_name AS student_name
                FROM orders o
                JOIN users u ON o.student_id = u.user_id
                ORDER BY o.order_id DESC
                """;
        return queryOrders(sql, null);
    }

    public List<Order> findByStudentId(long studentId) throws DatabaseOperationException {
        String sql = """
                SELECT o.*, u.full_name AS student_name
                FROM orders o
                JOIN users u ON o.student_id = u.user_id
                WHERE o.student_id = ?
                ORDER BY o.order_id DESC
                """;
        return queryOrders(sql, ps -> ps.setLong(1, studentId));
    }

    public List<Order> findByStatus(OrderStatus status) throws DatabaseOperationException {
        String sql = """
                SELECT o.*, u.full_name AS student_name
                FROM orders o
                JOIN users u ON o.student_id = u.user_id
                WHERE o.status = ?
                ORDER BY o.order_id ASC
                """;
        return queryOrders(sql, ps -> ps.setString(1, status.name()));
    }

    @Override
    public Order save(Order order) throws DatabaseOperationException {
        order.validate();
        Connection conn = getConnection();
        try {
            conn.setAutoCommit(false);
            long orderId = insertOrderHeader(conn, order);
            order.setId(orderId);
            for (OrderItem item : order.getItems()) {
                item.setOrderId(orderId);
                insertOrderItem(conn, item);
            }
            conn.commit();
            return order;
        } catch (SQLException e) {
            rollbackQuietly(conn);
            throw new DatabaseOperationException("Failed to save order.", e);
        } finally {
            restoreAutoCommitQuietly(conn);
        }
    }

    @Override
    public boolean update(Order order) throws DatabaseOperationException {
        String sql = "UPDATE orders SET status = ?, updated_at = ? WHERE order_id = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setString(1, order.getStatus().name());
            ps.setString(2, LocalDateTime.now().format(TS));
            ps.setLong(3, order.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to update order ID: " + order.getId(), e);
        }
    }

    @Override
    public boolean deleteById(Long id) throws DatabaseOperationException {
        String sql = "DELETE FROM orders WHERE order_id = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to delete order ID: " + id, e);
        }
    }

    private long insertOrderHeader(Connection conn, Order order) throws SQLException {
        String sql = """
                INSERT INTO orders (student_id, subtotal, discount_amount, tax_amount, grand_total,
                                    payment_method, status, placed_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, order.getStudentId());
            ps.setDouble(2, order.getSubtotal());
            ps.setDouble(3, order.getDiscountAmount());
            ps.setDouble(4, order.getTaxAmount());
            ps.setDouble(5, order.getGrandTotal());
            ps.setString(6, order.getPaymentMethod().name());
            ps.setString(7, order.getStatus().name());
            ps.setString(8, order.getCreatedAt());
            ps.setString(9, order.getUpdatedAt());
            ps.executeUpdate();
            return extractGeneratedKey(ps);
        }
    }

    private void insertOrderItem(Connection conn, OrderItem item) throws SQLException {
        String sql = """
                INSERT INTO order_items (order_id, item_id, item_name_snapshot, unit_price_snapshot, quantity, line_total)
                VALUES (?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, item.getOrderId());
            ps.setLong(2, item.getMenuItemId());
            ps.setString(3, item.getItemNameSnapshot());
            ps.setDouble(4, item.getUnitPriceSnapshot());
            ps.setInt(5, item.getQuantity());
            ps.setDouble(6, item.getLineTotal());
            ps.executeUpdate();
            item.setId(extractGeneratedKey(ps));
        }
    }

    private void deductMenuStockOrThrow(Connection conn, OrderItem item) throws SQLException {
        String sql = """
                UPDATE menu_items
                SET stock_qty = stock_qty - ?,
                    is_available = CASE WHEN (stock_qty - ?) <= 0 THEN 0 ELSE is_available END
                WHERE item_id = ? AND stock_qty >= ? AND is_available = 1
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, item.getQuantity());
            ps.setInt(2, item.getQuantity());
            ps.setLong(3, item.getMenuItemId());
            ps.setInt(4, item.getQuantity());
            int affected = ps.executeUpdate();
            if (affected == 0) {
                int currentStock = queryCurrentStock(conn, item.getMenuItemId());
                throw new InsufficientStockException(item.getItemNameSnapshot(), item.getQuantity(), currentStock);
            }
        }
    }

    private int queryCurrentStock(Connection conn, long itemId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT stock_qty FROM menu_items WHERE item_id = ?")) {
            ps.setLong(1, itemId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt("stock_qty") : 0;
            }
        }
    }

    private void deductStudentWalletOrThrow(Connection conn, long studentId, double amount) throws SQLException {
        String sql = """
                UPDATE users
                SET wallet_balance = wallet_balance - ?
                WHERE user_id = ? AND role = 'STUDENT' AND wallet_balance >= ?
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDouble(1, amount);
            ps.setLong(2, studentId);
            ps.setDouble(3, amount);
            if (ps.executeUpdate() == 0) {
                throw new SQLException("Insufficient Campus Wallet balance for student ID: " + studentId);
            }
        }
    }

    private void insertPayment(Connection conn, PaymentRecord payment) throws SQLException {
        String sql = """
                INSERT INTO payments (order_id, payment_method, amount_paid, payment_status, transaction_ref, paid_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, payment.getOrderId());
            ps.setString(2, payment.getPaymentMethod().name());
            ps.setDouble(3, payment.getAmountPaid());
            ps.setString(4, payment.getPaymentStatus());
            ps.setString(5, payment.getTransactionRef());
            ps.setString(6, payment.getPaidAt());
            ps.executeUpdate();
            payment.setId(extractGeneratedKey(ps));
        }
    }

    private void insertToken(Connection conn, Token token) throws SQLException {
        String sql = """
                INSERT INTO tokens (order_id, token_code, token_date, sequence_no, status, issued_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, token.getOrderId());
            ps.setString(2, token.getTokenCode());
            ps.setString(3, token.getTokenDate());
            ps.setInt(4, token.getSequenceNo());
            ps.setString(5, token.getStatus().name());
            ps.setString(6, token.getIssuedAt());
            ps.executeUpdate();
            token.setId(extractGeneratedKey(ps));
        }
    }

    private void insertReceipt(Connection conn, Receipt receipt) throws SQLException {
        String sql = """
                INSERT INTO receipts (order_id, receipt_number, receipt_text, file_path, generated_at)
                VALUES (?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, receipt.getOrderId());
            ps.setString(2, receipt.getReceiptNumber());
            ps.setString(3, receipt.getReceiptText());
            ps.setString(4, receipt.getFilePath());
            ps.setString(5, receipt.getGeneratedAt());
            ps.executeUpdate();
            receipt.setId(extractGeneratedKey(ps));
        }
    }

    private List<Order> queryOrders(String sql, SqlConsumer binder) throws DatabaseOperationException {
        List<Order> list = new ArrayList<>();
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            if (binder != null) {
                binder.accept(ps);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapOrderRow(rs));
                }
            }
            for (Order order : list) {
                order.setItems(findOrderItems(order.getId()));
            }
            return list;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to query orders.", e);
        }
    }

    private List<OrderItem> findOrderItems(long orderId) throws SQLException, DatabaseOperationException {
        List<OrderItem> items = new ArrayList<>();
        String sql = "SELECT * FROM order_items WHERE order_id = ? ORDER BY order_item_id ASC";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setLong(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    OrderItem oi = new OrderItem();
                    oi.setId(rs.getLong("order_item_id"));
                    oi.setOrderId(rs.getLong("order_id"));
                    oi.setMenuItemId(rs.getLong("item_id"));
                    oi.setItemNameSnapshot(rs.getString("item_name_snapshot"));
                    oi.setUnitPriceSnapshot(rs.getDouble("unit_price_snapshot"));
                    oi.setQuantity(rs.getInt("quantity"));
                    oi.setLineTotal(rs.getDouble("line_total"));
                    items.add(oi);
                }
            }
        }
        return items;
    }

    private Order mapOrderRow(ResultSet rs) throws SQLException {
        Order o = new Order();
        o.setId(rs.getLong("order_id"));
        o.setStudentId(rs.getLong("student_id"));
        o.setStudentName(rs.getString("student_name"));
        o.setSubtotal(rs.getDouble("subtotal"));
        o.setDiscountAmount(rs.getDouble("discount_amount"));
        o.setTaxAmount(rs.getDouble("tax_amount"));
        o.setGrandTotal(rs.getDouble("grand_total"));
        o.setPaymentMethod(PaymentMethod.valueOf(rs.getString("payment_method")));
        o.setStatus(OrderStatus.valueOf(rs.getString("status")));
        o.setCreatedAt(rs.getString("placed_at"));
        o.setUpdatedAt(rs.getString("updated_at"));
        return o;
    }

    private TokenStatus mapOrderToTokenStatus(OrderStatus status) {
        return switch (status) {
            case PLACED -> TokenStatus.WAITING;
            case PREPARING -> TokenStatus.IN_PROGRESS;
            case READY -> TokenStatus.READY_FOR_PICKUP;
            case COMPLETED -> TokenStatus.COLLECTED;
            case CANCELLED -> TokenStatus.EXPIRED;
        };
    }

    private void rollbackQuietly(Connection conn) {
        try {
            if (conn != null && !conn.getAutoCommit()) {
                conn.rollback();
            }
        } catch (SQLException ignored) {
        }
    }

    private void restoreAutoCommitQuietly(Connection conn) {
        try {
            if (conn != null && !conn.getAutoCommit()) {
                conn.setAutoCommit(true);
            }
        } catch (SQLException ignored) {
        }
    }

    @FunctionalInterface
    private interface SqlConsumer {
        void accept(PreparedStatement ps) throws SQLException;
    }
}
