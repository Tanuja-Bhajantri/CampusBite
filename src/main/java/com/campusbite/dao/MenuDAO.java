package com.campusbite.dao;

import com.campusbite.exception.DatabaseOperationException;
import com.campusbite.exception.DuplicateMenuItemException;
import com.campusbite.model.MenuItem;
import com.campusbite.model.enums.MenuCategory;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC DAO for {@code menu_items} CRUD, category/keyword queries, and stock updates.
 */
public class MenuDAO extends BaseDAO<MenuItem, Long> {

    @Override
    public Optional<MenuItem> findById(Long id) throws DatabaseOperationException {
        String sql = "SELECT * FROM menu_items WHERE item_id = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to find menu item ID: " + id, e);
        }
    }

    @Override
    public List<MenuItem> findAll() throws DatabaseOperationException {
        List<MenuItem> items = new ArrayList<>();
        String sql = "SELECT * FROM menu_items ORDER BY category ASC, name ASC";
        try (PreparedStatement ps = getConnection().prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                items.add(mapRow(rs));
            }
            return items;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to fetch all menu items.", e);
        }
    }

    public List<MenuItem> findByCategory(MenuCategory category) throws DatabaseOperationException {
        List<MenuItem> items = new ArrayList<>();
        String sql = "SELECT * FROM menu_items WHERE category = ? ORDER BY name ASC";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setString(1, category.name());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    items.add(mapRow(rs));
                }
            }
            return items;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to filter menu by category: " + category, e);
        }
    }

    public List<MenuItem> searchByKeyword(String keyword) throws DatabaseOperationException {
        List<MenuItem> items = new ArrayList<>();
        String pattern = "%" + (keyword == null ? "" : keyword.trim().toLowerCase()) + "%";
        String sql = "SELECT * FROM menu_items WHERE LOWER(name) LIKE ? OR LOWER(description) LIKE ? ORDER BY name ASC";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setString(1, pattern);
            ps.setString(2, pattern);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    items.add(mapRow(rs));
                }
            }
            return items;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to search menu items.", e);
        }
    }

    public MenuItem createItem(MenuItem item) throws DatabaseOperationException, DuplicateMenuItemException {
        item.validate();
        if (item.getStockQty() <= 0) {
            item.setAvailable(Boolean.FALSE);
        }
        String dupCheckSql = "SELECT item_id FROM menu_items WHERE LOWER(name) = LOWER(?)";
        try (PreparedStatement dupPs = getConnection().prepareStatement(dupCheckSql)) {
            dupPs.setString(1, item.getName().trim());
            try (ResultSet rs = dupPs.executeQuery()) {
                if (rs.next()) {
                    throw new DuplicateMenuItemException(item.getName());
                }
            }
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to validate unique menu item name.", e);
        }
        String sql = """
                INSERT INTO menu_items (name, category, description, price, stock_qty, prep_minutes,
                                        is_veg, is_available, dietary_tags, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = getConnection().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bindFields(ps, item);
            ps.setString(9, item.getDietaryTagsCsv());
            ps.setString(10, item.getCreatedAt());
            ps.executeUpdate();
            item.setId(extractGeneratedKey(ps));
            return item;
        } catch (SQLException e) {
            if (e.getMessage() != null && e.getMessage().toUpperCase().contains("UNIQUE")) {
                throw new DuplicateMenuItemException(item.getName());
            }
            throw new DatabaseOperationException("Failed to save menu item: " + item.getName(), e);
        }
    }

    @Override
    public MenuItem save(MenuItem item) throws DatabaseOperationException {
        try {
            return createItem(item);
        } catch (DuplicateMenuItemException e) {
            throw new DatabaseOperationException(e.getMessage(), e);
        }
    }

    @Override
    public boolean update(MenuItem item) throws DatabaseOperationException {
        item.validate();
        if (item.getStockQty() <= 0) {
            item.setAvailable(Boolean.FALSE);
        }
        String sql = """
                UPDATE menu_items
                SET name = ?, category = ?, description = ?, price = ?, stock_qty = ?,
                    prep_minutes = ?, is_veg = ?, is_available = ?, dietary_tags = ?
                WHERE item_id = ?
                """;
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            bindFields(ps, item);
            ps.setString(9, item.getDietaryTagsCsv());
            ps.setLong(10, item.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to update menu item ID: " + item.getId(), e);
        }
    }

    public boolean adjustStock(long itemId, int delta) throws DatabaseOperationException {
        String sql = """
                UPDATE menu_items
                SET stock_qty = stock_qty + ?,
                    is_available = CASE WHEN (stock_qty + ?) > 0 THEN 1 ELSE 0 END
                WHERE item_id = ? AND (stock_qty + ?) >= 0
                """;
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setInt(1, delta);
            ps.setInt(2, delta);
            ps.setLong(3, itemId);
            ps.setInt(4, delta);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to adjust stock for item ID: " + itemId, e);
        }
    }

    @Override
    public boolean deleteById(Long id) throws DatabaseOperationException {
        String sql = "DELETE FROM menu_items WHERE item_id = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to delete menu item ID: " + id, e);
        }
    }

    private void bindFields(PreparedStatement ps, MenuItem item) throws SQLException {
        ps.setString(1, item.getName().trim());
        ps.setString(2, item.getCategory().name());
        ps.setString(3, item.getDescription());
        ps.setDouble(4, item.getPrice());
        ps.setInt(5, item.getStockQty());
        ps.setInt(6, item.getPrepMinutes());
        ps.setInt(7, item.isVeg() ? 1 : 0);
        ps.setInt(8, Boolean.TRUE.equals(item.getAvailable()) ? 1 : 0);
    }

    private MenuItem mapRow(ResultSet rs) throws SQLException {
        return new MenuItem(
                rs.getLong("item_id"),
                rs.getString("name"),
                MenuCategory.valueOf(rs.getString("category")),
                rs.getString("description"),
                rs.getDouble("price"),
                rs.getInt("stock_qty"),
                rs.getInt("prep_minutes"),
                rs.getInt("is_veg") == 1,
                rs.getInt("is_available") == 1,
                rs.getString("dietary_tags"),
                rs.getString("created_at")
        );
    }
}
