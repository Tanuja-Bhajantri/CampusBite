package com.campusbite.dao;

import com.campusbite.config.SecurityConstants;
import com.campusbite.exception.DatabaseOperationException;
import com.campusbite.model.Token;
import com.campusbite.model.enums.TokenStatus;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC DAO for {@code tokens} table and atomic daily token sequence allocation.
 */
public class TokenDAO extends BaseDAO<Token, Long> {

    private static final DateTimeFormatter COMPACT_DATE = DateTimeFormatter.BASIC_ISO_DATE;

    /**
     * Atomically increments {@code daily_sequences} inside an active transaction connection
     * and returns the formatted token code (e.g., {@code CB-20261215-001}).
     */
    public synchronized int allocateNextDailySequence(Connection conn, String isoDate) throws SQLException {
        String upsertSql = """
                INSERT INTO daily_sequences (seq_date, last_seq) VALUES (?, 1)
                ON CONFLICT(seq_date) DO UPDATE SET last_seq = last_seq + 1
                """;
        try (PreparedStatement ps = conn.prepareStatement(upsertSql)) {
            ps.setString(1, isoDate);
            ps.executeUpdate();
        }

        String selectSql = "SELECT last_seq FROM daily_sequences WHERE seq_date = ?";
        try (PreparedStatement ps = conn.prepareStatement(selectSql)) {
            ps.setString(1, isoDate);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("last_seq");
                }
                throw new SQLException("Failed to read allocated daily sequence.");
            }
        }
    }

    public static String formatTokenCode(LocalDate date, int sequenceNo) {
        return String.format("%s-%s-%03d",
                SecurityConstants.TOKEN_PREFIX,
                date.format(COMPACT_DATE),
                sequenceNo);
    }

    @Override
    public Optional<Token> findById(Long id) throws DatabaseOperationException {
        String sql = "SELECT * FROM tokens WHERE token_id = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to find token ID: " + id, e);
        }
    }

    public Optional<Token> findByOrderId(long orderId) throws DatabaseOperationException {
        String sql = "SELECT * FROM tokens WHERE order_id = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setLong(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to find token for order ID: " + orderId, e);
        }
    }

    public Optional<Token> findByTokenCode(String tokenCode) throws DatabaseOperationException {
        String sql = "SELECT * FROM tokens WHERE token_code = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setString(1, tokenCode);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to find token code: " + tokenCode, e);
        }
    }

    public List<Token> findActiveTokens() throws DatabaseOperationException {
        List<Token> list = new ArrayList<>();
        String sql = """
                SELECT * FROM tokens
                WHERE status IN ('WAITING', 'IN_PROGRESS', 'READY_FOR_PICKUP')
                ORDER BY token_id ASC
                """;
        try (PreparedStatement ps = getConnection().prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to fetch active tokens.", e);
        }
    }

    @Override
    public List<Token> findAll() throws DatabaseOperationException {
        List<Token> list = new ArrayList<>();
        String sql = "SELECT * FROM tokens ORDER BY token_id DESC";
        try (PreparedStatement ps = getConnection().prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to list tokens.", e);
        }
    }

    @Override
    public Token save(Token token) throws DatabaseOperationException {
        token.validate();
        String sql = """
                INSERT INTO tokens (order_id, token_code, token_date, sequence_no, status, issued_at, ready_at, collected_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = getConnection().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, token.getOrderId());
            ps.setString(2, token.getTokenCode());
            ps.setString(3, token.getTokenDate());
            ps.setInt(4, token.getSequenceNo());
            ps.setString(5, token.getStatus().name());
            ps.setString(6, token.getIssuedAt());
            ps.setString(7, token.getReadyAt());
            ps.setString(8, token.getCollectedAt());
            ps.executeUpdate();
            token.setId(extractGeneratedKey(ps));
            return token;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to save token: " + token.getTokenCode(), e);
        }
    }

    @Override
    public boolean update(Token token) throws DatabaseOperationException {
        String sql = "UPDATE tokens SET status = ?, ready_at = ?, collected_at = ? WHERE token_id = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setString(1, token.getStatus().name());
            ps.setString(2, token.getReadyAt());
            ps.setString(3, token.getCollectedAt());
            ps.setLong(4, token.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to update token ID: " + token.getId(), e);
        }
    }

    @Override
    public boolean deleteById(Long id) throws DatabaseOperationException {
        String sql = "DELETE FROM tokens WHERE token_id = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to delete token ID: " + id, e);
        }
    }

    private Token mapRow(ResultSet rs) throws SQLException {
        Token t = new Token();
        t.setId(rs.getLong("token_id"));
        t.setOrderId(rs.getLong("order_id"));
        t.setTokenCode(rs.getString("token_code"));
        t.setTokenDate(rs.getString("token_date"));
        t.setSequenceNo(rs.getInt("sequence_no"));
        t.setStatus(TokenStatus.valueOf(rs.getString("status")));
        t.setIssuedAt(rs.getString("issued_at"));
        t.setCreatedAt(t.getIssuedAt());
        t.setReadyAt(rs.getString("ready_at"));
        t.setCollectedAt(rs.getString("collected_at"));
        return t;
    }
}
