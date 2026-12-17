package com.campusbite.dao;

import com.campusbite.exception.DatabaseOperationException;
import com.campusbite.model.Receipt;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC DAO for {@code receipts} table CRUD operations.
 */
public class ReceiptDAO extends BaseDAO<Receipt, Long> {

    @Override
    public Optional<Receipt> findById(Long id) throws DatabaseOperationException {
        String sql = "SELECT * FROM receipts WHERE receipt_id = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to find receipt ID: " + id, e);
        }
    }

    public Optional<Receipt> findByOrderId(long orderId) throws DatabaseOperationException {
        String sql = "SELECT * FROM receipts WHERE order_id = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setLong(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to find receipt for order ID: " + orderId, e);
        }
    }

    @Override
    public List<Receipt> findAll() throws DatabaseOperationException {
        List<Receipt> list = new ArrayList<>();
        String sql = "SELECT * FROM receipts ORDER BY receipt_id DESC";
        try (PreparedStatement ps = getConnection().prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to list receipts.", e);
        }
    }

    @Override
    public Receipt save(Receipt receipt) throws DatabaseOperationException {
        receipt.validate();
        String sql = """
                INSERT INTO receipts (order_id, receipt_number, receipt_text, file_path, generated_at)
                VALUES (?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = getConnection().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, receipt.getOrderId());
            ps.setString(2, receipt.getReceiptNumber());
            ps.setString(3, receipt.getReceiptText());
            ps.setString(4, receipt.getFilePath());
            ps.setString(5, receipt.getGeneratedAt());
            ps.executeUpdate();
            receipt.setId(extractGeneratedKey(ps));
            return receipt;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to save receipt: " + receipt.getReceiptNumber(), e);
        }
    }

    @Override
    public boolean update(Receipt receipt) throws DatabaseOperationException {
        String sql = "UPDATE receipts SET file_path = ?, receipt_text = ? WHERE receipt_id = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setString(1, receipt.getFilePath());
            ps.setString(2, receipt.getReceiptText());
            ps.setLong(3, receipt.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to update receipt ID: " + receipt.getId(), e);
        }
    }

    @Override
    public boolean deleteById(Long id) throws DatabaseOperationException {
        String sql = "DELETE FROM receipts WHERE receipt_id = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to delete receipt ID: " + id, e);
        }
    }

    private Receipt mapRow(ResultSet rs) throws SQLException {
        Receipt r = new Receipt();
        r.setId(rs.getLong("receipt_id"));
        r.setOrderId(rs.getLong("order_id"));
        r.setReceiptNumber(rs.getString("receipt_number"));
        r.setReceiptText(rs.getString("receipt_text"));
        r.setFilePath(rs.getString("file_path"));
        r.setGeneratedAt(rs.getString("generated_at"));
        r.setCreatedAt(r.getGeneratedAt());
        return r;
    }
}
