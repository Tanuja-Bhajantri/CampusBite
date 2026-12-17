package com.campusbite.dao;

import com.campusbite.exception.DatabaseOperationException;
import com.campusbite.model.PaymentRecord;
import com.campusbite.model.enums.PaymentMethod;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC DAO for {@code payments} table CRUD operations.
 */
public class PaymentDAO extends BaseDAO<PaymentRecord, Long> {

    @Override
    public Optional<PaymentRecord> findById(Long id) throws DatabaseOperationException {
        String sql = "SELECT * FROM payments WHERE payment_id = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to find payment ID: " + id, e);
        }
    }

    public Optional<PaymentRecord> findByOrderId(long orderId) throws DatabaseOperationException {
        String sql = "SELECT * FROM payments WHERE order_id = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setLong(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to find payment for order ID: " + orderId, e);
        }
    }

    @Override
    public List<PaymentRecord> findAll() throws DatabaseOperationException {
        List<PaymentRecord> list = new ArrayList<>();
        String sql = "SELECT * FROM payments ORDER BY payment_id DESC";
        try (PreparedStatement ps = getConnection().prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to list payments.", e);
        }
    }

    @Override
    public PaymentRecord save(PaymentRecord payment) throws DatabaseOperationException {
        payment.validate();
        String sql = """
                INSERT INTO payments (order_id, payment_method, amount_paid, payment_status, transaction_ref, paid_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = getConnection().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, payment.getOrderId());
            ps.setString(2, payment.getPaymentMethod().name());
            ps.setDouble(3, payment.getAmountPaid());
            ps.setString(4, payment.getPaymentStatus());
            ps.setString(5, payment.getTransactionRef());
            ps.setString(6, payment.getPaidAt());
            ps.executeUpdate();
            payment.setId(extractGeneratedKey(ps));
            return payment;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to save payment record.", e);
        }
    }

    @Override
    public boolean update(PaymentRecord payment) throws DatabaseOperationException {
        String sql = "UPDATE payments SET payment_status = ? WHERE payment_id = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setString(1, payment.getPaymentStatus());
            ps.setLong(2, payment.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to update payment status.", e);
        }
    }

    @Override
    public boolean deleteById(Long id) throws DatabaseOperationException {
        String sql = "DELETE FROM payments WHERE payment_id = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to delete payment ID: " + id, e);
        }
    }

    private PaymentRecord mapRow(ResultSet rs) throws SQLException {
        PaymentRecord rec = new PaymentRecord();
        rec.setId(rs.getLong("payment_id"));
        rec.setOrderId(rs.getLong("order_id"));
        rec.setPaymentMethod(PaymentMethod.valueOf(rs.getString("payment_method")));
        rec.setAmountPaid(rs.getDouble("amount_paid"));
        rec.setPaymentStatus(rs.getString("payment_status"));
        rec.setTransactionRef(rs.getString("transaction_ref"));
        rec.setPaidAt(rs.getString("paid_at"));
        rec.setCreatedAt(rec.getPaidAt());
        return rec;
    }
}
