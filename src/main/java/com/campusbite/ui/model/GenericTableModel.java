package com.campusbite.ui.model;

import javax.swing.table.AbstractTableModel;
import java.util.ArrayList;
import java.util.List;

/**
 * Reusable generic Swing {@link AbstractTableModel} supporting typed row collections.
 *
 * <p>Demonstrates Module 5 Generics integrated with Java Swing JTables.
 *
 * @param <T> row entity type
 */
public class GenericTableModel<T> extends AbstractTableModel {

    private final String[] columnNames;
    private final List<T> rows = new ArrayList<>();
    private final ColumnValueExtractor<T> extractor;

    @FunctionalInterface
    public interface ColumnValueExtractor<T> {
        Object getValue(T row, int columnIndex);
    }

    public GenericTableModel(String[] columnNames, ColumnValueExtractor<T> extractor) {
        this.columnNames = columnNames;
        this.extractor = extractor;
    }

    public void setRows(List<T> newRows) {
        rows.clear();
        if (newRows != null) {
            rows.addAll(newRows);
        }
        fireTableDataChanged();
    }

    public T getRowAt(int rowIndex) {
        if (rowIndex < 0 || rowIndex >= rows.size()) {
            return null;
        }
        return rows.get(rowIndex);
    }

    public List<T> getRows() {
        return new ArrayList<>(rows);
    }

    @Override
    public int getRowCount() {
        return rows.size();
    }

    @Override
    public int getColumnCount() {
        return columnNames.length;
    }

    @Override
    public String getColumnName(int column) {
        return columnNames[column];
    }

    @Override
    public Object getValueAt(int rowIndex, int columnIndex) {
        return extractor.getValue(rows.get(rowIndex), columnIndex);
    }
}
