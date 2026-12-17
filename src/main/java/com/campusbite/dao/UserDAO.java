package com.campusbite.dao;

import com.campusbite.exception.DatabaseOperationException;
import com.campusbite.model.AdminUser;
import com.campusbite.model.StudentUser;
import com.campusbite.model.User;
import com.campusbite.model.enums.UserRole;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC DAO for {@code users} table supporting polymorphic {@link StudentUser} and {@link AdminUser}.
 */
public class UserDAO extends BaseDAO<User, Long> {

    @Override
    public Optional<User> findById(Long id) throws DatabaseOperationException {
        String sql = "SELECT * FROM users WHERE user_id = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new DatabaseOperationException("Error finding user by ID: " + id, e);
        }
    }

    public Optional<User> findByUsername(String username) throws DatabaseOperationException {
        String sql = "SELECT * FROM users WHERE LOWER(username) = LOWER(?)";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setString(1, username != null ? username.trim() : "");
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new DatabaseOperationException("Error finding user by username: " + username, e);
        }
    }

    @Override
    public List<User> findAll() throws DatabaseOperationException {
        List<User> list = new ArrayList<>();
        String sql = "SELECT * FROM users ORDER BY user_id ASC";
        try (PreparedStatement ps = getConnection().prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Error listing users.", e);
        }
    }

    @Override
    public User save(User user) throws DatabaseOperationException {
        user.validate();
        String sql = """
                INSERT INTO users (username, password_hash, full_name, role, roll_number, department,
                                   wallet_balance, staff_id, counter_booth, is_active, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = getConnection().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, user.getUsername().trim());
            ps.setString(2, user.getPasswordHash());
            ps.setString(3, user.getFullName().trim());
            ps.setString(4, user.getRole().name());

            if (user instanceof StudentUser student) {
                ps.setString(5, student.getRollNumber());
                ps.setString(6, student.getDepartment());
                ps.setDouble(7, student.getWalletBalance());
                ps.setNull(8, Types.VARCHAR);
                ps.setNull(9, Types.INTEGER);
            } else if (user instanceof AdminUser admin) {
                ps.setNull(5, Types.VARCHAR);
                ps.setNull(6, Types.VARCHAR);
                ps.setDouble(7, 0.0);
                ps.setString(8, admin.getStaffId());
                ps.setInt(9, admin.getCounterBooth());
            } else {
                throw new IllegalArgumentException("Unsupported User subtype: " + user.getClass().getName());
            }

            ps.setInt(10, user.isActive() ? 1 : 0);
            ps.setString(11, user.getCreatedAt());
            ps.executeUpdate();
            user.setId(extractGeneratedKey(ps));
            return user;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to save user: " + user.getUsername(), e);
        }
    }

    @Override
    public boolean update(User user) throws DatabaseOperationException {
        user.validate();
        String sql = """
                UPDATE users
                SET full_name = ?, roll_number = ?, department = ?, wallet_balance = ?,
                    staff_id = ?, counter_booth = ?, is_active = ?
                WHERE user_id = ?
                """;
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setString(1, user.getFullName().trim());
            if (user instanceof StudentUser student) {
                ps.setString(2, student.getRollNumber());
                ps.setString(3, student.getDepartment());
                ps.setDouble(4, student.getWalletBalance());
                ps.setNull(5, Types.VARCHAR);
                ps.setNull(6, Types.INTEGER);
            } else if (user instanceof AdminUser admin) {
                ps.setNull(2, Types.VARCHAR);
                ps.setNull(3, Types.VARCHAR);
                ps.setDouble(4, 0.0);
                ps.setString(5, admin.getStaffId());
                ps.setInt(6, admin.getCounterBooth());
            }
            ps.setInt(7, user.isActive() ? 1 : 0);
            ps.setLong(8, user.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to update user ID: " + user.getId(), e);
        }
    }

    public boolean updateWalletBalance(long userId, double newBalance) throws DatabaseOperationException {
        if (newBalance < 0) {
            throw new IllegalArgumentException("Wallet balance cannot be negative.");
        }
        String sql = "UPDATE users SET wallet_balance = ? WHERE user_id = ? AND role = 'STUDENT'";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setDouble(1, newBalance);
            ps.setLong(2, userId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to update wallet balance for user " + userId, e);
        }
    }

    @Override
    public boolean deleteById(Long id) throws DatabaseOperationException {
        String sql = "DELETE FROM users WHERE user_id = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to delete user ID: " + id, e);
        }
    }

    private User mapRow(ResultSet rs) throws SQLException {
        long id = rs.getLong("user_id");
        String username = rs.getString("username");
        String hash = rs.getString("password_hash");
        String fullName = rs.getString("full_name");
        UserRole role = UserRole.valueOf(rs.getString("role"));
        boolean active = rs.getInt("is_active") == 1;
        String createdAt = rs.getString("created_at");

        if (role == UserRole.STUDENT) {
            return new StudentUser(
                    id, username, hash, fullName,
                    rs.getString("roll_number"),
                    rs.getString("department"),
                    rs.getDouble("wallet_balance"),
                    active, createdAt
            );
        }
        return new AdminUser(
                id, username, hash, fullName,
                rs.getString("staff_id"),
                (byte) rs.getInt("counter_booth"),
                active, createdAt
        );
    }
}
