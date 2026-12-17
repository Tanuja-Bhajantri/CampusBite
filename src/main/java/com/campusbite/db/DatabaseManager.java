package com.campusbite.db;

import com.campusbite.config.AppConstants;
import com.campusbite.exception.DatabaseOperationException;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Singleton JDBC connection manager for the embedded SQLite database.
 *
 * <p>Ensures parent directories exist, enables SQLite foreign keys, initializes schema/seed data,
 * and supports reopening connections cleanly so persistence across restarts is guaranteed.
 */
public final class DatabaseManager {

    private static DatabaseManager instance;

    private String dbPath;
    private Connection connection;
    private final ConnectionValidator validator = new ConnectionValidator();
    private final SchemaInitializer schemaInitializer = new SchemaInitializer();

    private DatabaseManager(String dbPath) {
        this.dbPath = dbPath;
    }

    public static synchronized DatabaseManager getInstance() {
        if (instance == null) {
            instance = new DatabaseManager(AppConstants.DEFAULT_DB_PATH);
        }
        return instance;
    }

    /**
     * Points the singleton to a specific SQLite file (used by CLI {@code --db=} or tests)
     * and initializes tables + sample data.
     */
    public synchronized void initialize(String targetDbPath) throws DatabaseOperationException {
        if (targetDbPath != null && !targetDbPath.isBlank()) {
            if (!targetDbPath.equals(this.dbPath)) {
                closeQuietly();
                this.dbPath = targetDbPath;
            }
        }
        getConnection();
    }

    public synchronized Connection getConnection() throws DatabaseOperationException {
        try {
            if (!validator.isHealthy(connection)) {
                openAndInitialize();
            }
            return connection;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Failed to open SQLite database at " + dbPath, e);
        }
    }

    private void openAndInitialize() throws SQLException {
        File dbFile = new File(dbPath);
        File parent = dbFile.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        String jdbcUrl = "jdbc:sqlite:" + dbFile.getPath();
        connection = DriverManager.getConnection(jdbcUrl);
        validator.enableForeignKeys(connection);
        schemaInitializer.initializeSchema(connection);
    }

    public synchronized void closeQuietly() {
        if (connection != null) {
            try {
                if (!connection.isClosed()) {
                    connection.close();
                }
            } catch (SQLException ignored) {
                // Safe close on shutdown
            } finally {
                connection = null;
            }
        }
    }

    public synchronized String getDbPath() {
        return dbPath;
    }
}
