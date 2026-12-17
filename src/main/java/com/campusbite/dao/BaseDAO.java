package com.campusbite.dao;

import com.campusbite.db.DatabaseManager;
import com.campusbite.exception.DatabaseOperationException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/**
 * Abstract generic DAO with two type parameters defining standard JDBC CRUD operations.
 *
 * <p>Demonstrates Module 2 (abstract classes, {@code protected} helpers) and
 * Module 5 (generic class with two type parameters {@code <T, ID>}).
 *
 * @param <T>  domain entity type
 * @param <ID> primary key type
 */
public abstract class BaseDAO<T, ID> {

    protected Connection getConnection() throws DatabaseOperationException {
        return DatabaseManager.getInstance().getConnection();
    }

    protected long extractGeneratedKey(PreparedStatement ps) throws SQLException {
        try (ResultSet keys = ps.getGeneratedKeys()) {
            if (keys.next()) {
                return keys.getLong(1);
            }
            throw new SQLException("No generated key returned by SQLite.");
        }
    }

    public abstract Optional<T> findById(ID id) throws DatabaseOperationException;

    public abstract List<T> findAll() throws DatabaseOperationException;

    public abstract T save(T entity) throws DatabaseOperationException;

    public abstract boolean update(T entity) throws DatabaseOperationException;

    public abstract boolean deleteById(ID id) throws DatabaseOperationException;
}
