package com.campusbite.db;

import com.campusbite.util.PasswordUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Package-private SQLite schema DDL creator and sample data seeder.
 * Creates all tables with primary keys, foreign keys, check constraints, and indexes.
 */
class SchemaInitializer {

    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    void initializeSchema(Connection conn) throws SQLException {
        createTables(conn);
        migrateMenuCategoriesIfNeeded(conn);
        createIndexes(conn);
        seedInitialUsers(conn);
        seedInitialMenuItems(conn);
    }

    private void createTables(Connection conn) throws SQLException {
        String[] ddlStatements = {
                """
                CREATE TABLE IF NOT EXISTS users (
                    user_id INTEGER PRIMARY KEY AUTOINCREMENT,
                    username TEXT NOT NULL UNIQUE,
                    password_hash TEXT NOT NULL,
                    full_name TEXT NOT NULL,
                    role TEXT NOT NULL CHECK (role IN ('STUDENT', 'ADMIN')),
                    roll_number TEXT,
                    department TEXT,
                    wallet_balance REAL NOT NULL DEFAULT 500.0 CHECK (wallet_balance >= 0),
                    staff_id TEXT,
                    counter_booth INTEGER,
                    is_active INTEGER NOT NULL DEFAULT 1 CHECK (is_active IN (0, 1)),
                    created_at TEXT NOT NULL
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS menu_items (
                    item_id INTEGER PRIMARY KEY AUTOINCREMENT,
                    name TEXT NOT NULL UNIQUE,
                    category TEXT NOT NULL CHECK (category IN ('SOUTH_INDIAN', 'RICE', 'NORTH_INDIAN', 'BREAKFAST', 'LUNCH', 'SNACKS', 'BEVERAGES', 'COMBO')),
                    description TEXT,
                    price REAL NOT NULL CHECK (price > 0),
                    stock_qty INTEGER NOT NULL DEFAULT 0 CHECK (stock_qty >= 0),
                    prep_minutes INTEGER NOT NULL DEFAULT 5 CHECK (prep_minutes > 0),
                    is_veg INTEGER NOT NULL DEFAULT 1 CHECK (is_veg IN (0, 1)),
                    is_available INTEGER NOT NULL DEFAULT 1 CHECK (is_available IN (0, 1)),
                    dietary_tags TEXT,
                    created_at TEXT NOT NULL
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS orders (
                    order_id INTEGER PRIMARY KEY AUTOINCREMENT,
                    student_id INTEGER NOT NULL REFERENCES users(user_id),
                    subtotal REAL NOT NULL CHECK (subtotal >= 0),
                    discount_amount REAL NOT NULL DEFAULT 0 CHECK (discount_amount >= 0),
                    tax_amount REAL NOT NULL CHECK (tax_amount >= 0),
                    grand_total REAL NOT NULL CHECK (grand_total >= 0),
                    payment_method TEXT NOT NULL CHECK (payment_method IN ('CAMPUS_WALLET', 'UPI', 'CASH_COUNTER')),
                    status TEXT NOT NULL CHECK (status IN ('PLACED', 'PREPARING', 'READY', 'COMPLETED', 'CANCELLED')),
                    placed_at TEXT NOT NULL,
                    updated_at TEXT NOT NULL
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS order_items (
                    order_item_id INTEGER PRIMARY KEY AUTOINCREMENT,
                    order_id INTEGER NOT NULL REFERENCES orders(order_id) ON DELETE CASCADE,
                    item_id INTEGER NOT NULL REFERENCES menu_items(item_id),
                    item_name_snapshot TEXT NOT NULL,
                    unit_price_snapshot REAL NOT NULL,
                    quantity INTEGER NOT NULL CHECK (quantity > 0),
                    line_total REAL NOT NULL CHECK (line_total >= 0)
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS payments (
                    payment_id INTEGER PRIMARY KEY AUTOINCREMENT,
                    order_id INTEGER NOT NULL UNIQUE REFERENCES orders(order_id) ON DELETE CASCADE,
                    payment_method TEXT NOT NULL CHECK (payment_method IN ('CAMPUS_WALLET', 'UPI', 'CASH_COUNTER')),
                    amount_paid REAL NOT NULL CHECK (amount_paid >= 0),
                    payment_status TEXT NOT NULL CHECK (payment_status IN ('SUCCESS', 'PENDING', 'FAILED', 'REFUNDED')),
                    transaction_ref TEXT NOT NULL UNIQUE,
                    paid_at TEXT NOT NULL
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS tokens (
                    token_id INTEGER PRIMARY KEY AUTOINCREMENT,
                    order_id INTEGER NOT NULL UNIQUE REFERENCES orders(order_id) ON DELETE CASCADE,
                    token_code TEXT NOT NULL UNIQUE,
                    token_date TEXT NOT NULL,
                    sequence_no INTEGER NOT NULL,
                    status TEXT NOT NULL CHECK (status IN ('WAITING', 'IN_PROGRESS', 'READY_FOR_PICKUP', 'COLLECTED', 'EXPIRED')),
                    issued_at TEXT NOT NULL,
                    ready_at TEXT,
                    collected_at TEXT
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS receipts (
                    receipt_id INTEGER PRIMARY KEY AUTOINCREMENT,
                    order_id INTEGER NOT NULL UNIQUE REFERENCES orders(order_id) ON DELETE CASCADE,
                    receipt_number TEXT NOT NULL UNIQUE,
                    receipt_text TEXT NOT NULL,
                    file_path TEXT,
                    generated_at TEXT NOT NULL
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS daily_sequences (
                    seq_date TEXT PRIMARY KEY,
                    last_seq INTEGER NOT NULL DEFAULT 0
                )
                """
        };

        try (Statement stmt = conn.createStatement()) {
            for (String ddl : ddlStatements) {
                stmt.execute(ddl);
            }
        }
    }

    private void createIndexes(Connection conn) throws SQLException {
        String[] indexes = {
                "CREATE INDEX IF NOT EXISTS idx_orders_student ON orders(student_id, placed_at)",
                "CREATE INDEX IF NOT EXISTS idx_orders_status ON orders(status)",
                "CREATE INDEX IF NOT EXISTS idx_tokens_date_status ON tokens(token_date, status)",
                "CREATE INDEX IF NOT EXISTS idx_menu_category ON menu_items(category)"
        };
        try (Statement stmt = conn.createStatement()) {
            for (String idx : indexes) {
                stmt.execute(idx);
            }
        }
    }

    private void seedInitialUsers(Connection conn) throws SQLException {
        if (hasRows(conn, "users")) {
            return;
        }
        String now = LocalDateTime.now().format(TS);
        String sql = """
                INSERT INTO users (username, password_hash, full_name, role, roll_number, department,
                                   wallet_balance, staff_id, counter_booth, is_active, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 1, ?)
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            // Student 1
            ps.setString(1, "student1");
            ps.setString(2, PasswordUtil.hash("pass123"));
            ps.setString(3, "Aarav Patel");
            ps.setString(4, "STUDENT");
            ps.setString(5, "CS202501");
            ps.setString(6, "Computer Science");
            ps.setDouble(7, 800.00);
            ps.setNull(8, java.sql.Types.VARCHAR);
            ps.setNull(9, java.sql.Types.INTEGER);
            ps.setString(10, now);
            ps.addBatch();

            // Student 2
            ps.setString(1, "student2");
            ps.setString(2, PasswordUtil.hash("pass123"));
            ps.setString(3, "Diya Nair");
            ps.setString(4, "STUDENT");
            ps.setString(5, "EC202514");
            ps.setString(6, "Electronics");
            ps.setDouble(7, 650.00);
            ps.setNull(8, java.sql.Types.VARCHAR);
            ps.setNull(9, java.sql.Types.INTEGER);
            ps.setString(10, now);
            ps.addBatch();

            // Admin
            ps.setString(1, "admin");
            ps.setString(2, PasswordUtil.hash("admin123"));
            ps.setString(3, "Ramesh Rao");
            ps.setString(4, "ADMIN");
            ps.setNull(5, java.sql.Types.VARCHAR);
            ps.setNull(6, java.sql.Types.VARCHAR);
            ps.setDouble(7, 0.00);
            ps.setString(8, "STF-101");
            ps.setInt(9, 1);
            ps.setString(10, now);
            ps.addBatch();

            ps.executeBatch();
        }
    }

    private void migrateMenuCategoriesIfNeeded(Connection conn) throws SQLException {
        String existingDdl = "";
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT sql FROM sqlite_master WHERE type='table' AND name='menu_items'");
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                existingDdl = rs.getString(1);
            }
        }
        if (existingDdl == null || existingDdl.contains("'SOUTH_INDIAN'")) {
            return;
        }
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("PRAGMA foreign_keys = OFF");
            stmt.execute("""
                    CREATE TABLE menu_items_migrated (
                        item_id INTEGER PRIMARY KEY AUTOINCREMENT,
                        name TEXT NOT NULL UNIQUE,
                        category TEXT NOT NULL CHECK (category IN ('SOUTH_INDIAN', 'RICE', 'NORTH_INDIAN', 'BREAKFAST', 'LUNCH', 'SNACKS', 'BEVERAGES', 'COMBO')),
                        description TEXT,
                        price REAL NOT NULL CHECK (price > 0),
                        stock_qty INTEGER NOT NULL DEFAULT 0 CHECK (stock_qty >= 0),
                        prep_minutes INTEGER NOT NULL DEFAULT 5 CHECK (prep_minutes > 0),
                        is_veg INTEGER NOT NULL DEFAULT 1 CHECK (is_veg IN (0, 1)),
                        is_available INTEGER NOT NULL DEFAULT 1 CHECK (is_available IN (0, 1)),
                        dietary_tags TEXT,
                        created_at TEXT NOT NULL
                    )
                    """);
            stmt.execute("""
                    INSERT INTO menu_items_migrated
                        (item_id, name, category, description, price, stock_qty, prep_minutes,
                         is_veg, is_available, dietary_tags, created_at)
                    SELECT item_id, name, category, description, price, stock_qty, prep_minutes,
                           is_veg, is_available, dietary_tags, created_at
                    FROM menu_items
                    """);
            stmt.execute("DROP TABLE menu_items");
            stmt.execute("ALTER TABLE menu_items_migrated RENAME TO menu_items");
            stmt.execute("PRAGMA foreign_keys = ON");
        }
    }

    private void seedInitialMenuItems(Connection conn) throws SQLException {
        String now = LocalDateTime.now().format(TS);
        String insertSql = """
                INSERT INTO menu_items (name, category, description, price, stock_qty, prep_minutes,
                                        is_veg, is_available, dietary_tags, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        // Object[]: {name, category, description, price, stockQty, prepMins, isVeg, isAvailable, tags}
        Object[][] sampleItems = {
                // Original starter items (preserved if already present)
                {"Idli Sambar (3 pcs)", "BREAKFAST", "Steamed idlis served with hot sambar", 40.0, 40, 4, 1, 1, "VEG,LIGHT,HEALTHY"},
                {"Poha Bowl", "BREAKFAST", "Flattened rice tossed with peanuts & lemon", 35.0, 25, 4, 1, 1, "VEG,QUICK"},
                {"Veg Dum Biryani", "LUNCH", "Aromatic basmati biryani with raita", 110.0, 25, 8, 1, 1, "VEG,SPICY,POPULAR"},
                {"Chicken Biryani", "LUNCH", "Classic campus spiced chicken biryani with raita", 145.0, 20, 10, 0, 1, "NON_VEG,SPICY,POPULAR"},
                {"Paneer Tikka Roll", "SNACKS", "Charred paneer cubes wrapped in flaky paratha", 85.0, 25, 6, 1, 1, "VEG,PROTEIN"},
                {"Samosa Plate (2 pcs)", "SNACKS", "Crispy potato samosas with tamarind chutney", 30.0, 50, 3, 1, 1, "VEG,QUICK,POPULAR"},
                {"Masala Chai", "BEVERAGES", "Fresh ginger & cardamom campus tea", 15.0, 80, 2, 1, 1, "VEG,HOT,QUICK"},
                {"Cold Coffee", "BEVERAGES", "Chilled blended espresso coffee", 55.0, 35, 3, 1, 1, "VEG,COLD,POPULAR"},
                {"Student Lunch Combo", "COMBO", "Mini Veg Biryani + Paneer Roll + Cold Coffee", 190.0, 15, 9, 1, 1, "VEG,COMBO,VALUE"},

                // Requested South Indian items
                {"Idli", "SOUTH_INDIAN", "Soft steamed rice cakes with coconut chutney & sambar", 30.0, 35, 4, 1, 1, "VEG,SOUTH_INDIAN,LIGHT"},
                {"Vada", "SOUTH_INDIAN", "Crispy golden medu vada served with sambar & chutney", 25.0, 30, 4, 1, 1, "VEG,SOUTH_INDIAN,CRISPY"},
                {"Masala Dosa", "SOUTH_INDIAN", "Crispy rice crepe with spiced potato & chutney", 60.0, 30, 6, 1, 1, "VEG,SOUTH_INDIAN,POPULAR"},
                {"Plain Dosa", "SOUTH_INDIAN", "Golden crisp plain dosa with chutney & sambar", 45.0, 30, 5, 1, 1, "VEG,SOUTH_INDIAN,LIGHT"},
                {"Set Dosa", "SOUTH_INDIAN", "Fluffy spongy set of 3 dosas with veg sagu & chutney", 50.0, 25, 6, 1, 1, "VEG,SOUTH_INDIAN"},

                // Requested Rice items
                {"Veg Fried Rice", "RICE", "Wok-tossed basmati rice with fresh garden vegetables", 90.0, 25, 7, 1, 1, "VEG,RICE,POPULAR"},
                {"Jeera Rice", "RICE", "Fragrant cumin-tempered basmati rice", 80.0, 25, 6, 1, 1, "VEG,RICE,LIGHT"},

                // Requested North Indian items
                {"Paneer Butter Masala", "NORTH_INDIAN", "Rich creamy tomato gravy with soft paneer cubes", 120.0, 20, 8, 1, 1, "VEG,NORTH_INDIAN,POPULAR"},
                {"Chapati", "NORTH_INDIAN", "Soft whole-wheat tawa chapati", 15.0, 60, 3, 1, 1, "VEG,NORTH_INDIAN,LIGHT"},

                // Requested Snacks items
                {"Samosa", "SNACKS", "Crispy spiced potato samosa with mint chutney", 20.0, 45, 3, 1, 1, "VEG,SNACKS,QUICK"},
                {"Veg Puff", "SNACKS", "Flaky baked puff pastry with spiced vegetable filling", 25.0, 0, 4, 1, 0, "VEG,SNACKS"},
                {"Sandwich", "SNACKS", "Grilled vegetable cheese sandwich with green chutney", 50.0, 25, 5, 1, 1, "VEG,SNACKS,QUICK"},
                {"French Fries", "SNACKS", "Crispy salted golden potato fries", 60.0, 0, 5, 1, 0, "VEG,SNACKS"},

                // Requested Beverages items
                {"Tea", "BEVERAGES", "Hot freshly brewed campus tea", 15.0, 60, 2, 1, 1, "VEG,BEVERAGES,HOT"},
                {"Coffee", "BEVERAGES", "Hot South Indian style filter coffee", 20.0, 50, 2, 1, 1, "VEG,BEVERAGES,HOT"},
                {"Fresh Lime Juice", "BEVERAGES", "Chilled fresh squeezed lime cooler", 35.0, 0, 3, 1, 0, "VEG,BEVERAGES,COLD"},
                {"Badam Milk", "BEVERAGES", "Rich cardamom & almond flavored warm milk", 35.0, 25, 3, 1, 1, "VEG,BEVERAGES,POPULAR"}
        };

        try (PreparedStatement checkPs = conn.prepareStatement(
                "SELECT item_id FROM menu_items WHERE LOWER(name) = LOWER(?)");
             PreparedStatement insertPs = conn.prepareStatement(insertSql)) {
            for (Object[] item : sampleItems) {
                String name = (String) item[0];
                checkPs.setString(1, name);
                try (ResultSet rs = checkPs.executeQuery()) {
                    if (rs.next()) {
                        continue; // Idempotent: preserve existing item & orders without duplicates
                    }
                }
                insertPs.setString(1, name);
                insertPs.setString(2, (String) item[1]);
                insertPs.setString(3, (String) item[2]);
                insertPs.setDouble(4, (Double) item[3]);
                insertPs.setInt(5, (Integer) item[4]);
                insertPs.setInt(6, (Integer) item[5]);
                insertPs.setInt(7, (Integer) item[6]);
                insertPs.setInt(8, (Integer) item[7]);
                insertPs.setString(9, (String) item[8]);
                insertPs.setString(10, now);
                insertPs.executeUpdate();
            }
        }
    }

    private boolean hasRows(Connection conn, String tableName) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM " + tableName);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() && rs.getInt(1) > 0;
        }
    }
}
