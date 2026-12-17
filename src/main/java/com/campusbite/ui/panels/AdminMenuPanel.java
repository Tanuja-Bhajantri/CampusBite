package com.campusbite.ui.panels;

import com.campusbite.config.AppConstants;
import com.campusbite.exception.DatabaseOperationException;
import com.campusbite.exception.DuplicateMenuItemException;
import com.campusbite.model.MenuItem;
import com.campusbite.model.enums.MenuCategory;
import com.campusbite.service.MenuService;
import com.campusbite.ui.ThemeManager;
import com.campusbite.ui.components.WrapPanel;
import com.campusbite.ui.model.GenericTableModel;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

/**
 * Admin Food/Menu CRUD Management screen connected to {@link MenuService}.
 */
public class AdminMenuPanel extends JPanel {

    private final MenuService menuService;
    private final Runnable onMenuChanged;

    private final GenericTableModel<MenuItem> tableModel;
    private final JTable menuTable;

    private final JTextField nameField = new JTextField(18);
    private final JComboBox<MenuCategory> categoryCombo = new JComboBox<>(MenuCategory.values());
    private final JTextField descField = new JTextField(18);
    private final JTextField priceField = new JTextField(10);
    private final JTextField stockField = new JTextField(10);
    private final JTextField prepField = new JTextField("5", 10);
    private final JTextField tagsField = new JTextField("VEG", 18);
    private final JCheckBox vegCheck = new JCheckBox("Vegetarian", true);
    private final JCheckBox availableCheck = new JCheckBox("Available", true);

    private MenuItem selectedItem;

    public AdminMenuPanel(MenuService menuService, Runnable onMenuChanged) {
        this.menuService = menuService;
        this.onMenuChanged = onMenuChanged;

        this.tableModel = new GenericTableModel<>(
                new String[]{"ID", "Name", "Category", "Price", "Stock", "Veg", "Status"},
                (item, col) -> switch (col) {
                    case 0 -> item.getId();
                    case 1 -> item.getName();
                    case 2 -> item.getCategory().getDisplayName();
                    case 3 -> String.format("%c%.2f", AppConstants.CURRENCY_SYMBOL, item.getPrice());
                    case 4 -> item.getStockQty();
                    case 5 -> item.getVegBadge();
                    case 6 -> item.isOrderable() ? "Available" : "Sold Out";
                    default -> "";
                }
        );
        this.menuTable = new JTable(tableModel);
        buildUI();
        refreshMenu();
    }

    private void buildUI() {
        setLayout(new BorderLayout());
        setOpaque(false);

        JPanel leftCard = ThemeManager.createCardPanel();
        leftCard.setLayout(new BorderLayout(0, 8));
        leftCard.add(ThemeManager.createSectionHeader("Menu Items Catalog"), BorderLayout.NORTH);
        leftCard.add(new JScrollPane(menuTable), BorderLayout.CENTER);

        menuTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                populateForm(tableModel.getRowAt(menuTable.getSelectedRow()));
            }
        });

        JPanel rightCard = ThemeManager.createCardPanel();
        rightCard.setLayout(new BorderLayout(0, 10));
        rightCard.setPreferredSize(new Dimension(380, 0));
        rightCard.add(ThemeManager.createSectionHeader("Item Editor"), BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 4, 5, 4);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        addRow(form, gbc, 0, "Name:", nameField);
        addRow(form, gbc, 1, "Category:", categoryCombo);
        addRow(form, gbc, 2, "Description:", descField);
        addRow(form, gbc, 3, "Price (₹):", priceField);
        addRow(form, gbc, 4, "Stock Qty:", stockField);
        addRow(form, gbc, 5, "Prep Minutes:", prepField);
        addRow(form, gbc, 6, "Tags (CSV):", tagsField);

        vegCheck.setOpaque(false);
        availableCheck.setOpaque(false);
        JPanel checks = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        checks.setOpaque(false);
        checks.add(vegCheck);
        checks.add(availableCheck);
        gbc.gridx = 0;
        gbc.gridy = 7;
        gbc.gridwidth = 2;
        form.add(checks, gbc);

        WrapPanel btnGrid = new WrapPanel(8, 6);
        btnGrid.setOpaque(false);

        JButton addBtn = ThemeManager.createPrimaryButton("Add New");
        JButton updateBtn = ThemeManager.createPrimaryButton("Update");
        JButton restockBtn = ThemeManager.createSecondaryButton("+10 Stock");
        JButton toggleAvailBtn = ThemeManager.createSecondaryButton("Toggle Availability");
        JButton deleteBtn = ThemeManager.createDangerButton("Delete");
        JButton clearBtn = ThemeManager.createSecondaryButton("Clear");

        addBtn.addActionListener(e -> handleAdd());
        updateBtn.addActionListener(e -> handleUpdate());
        restockBtn.addActionListener(e -> handleRestock());
        toggleAvailBtn.addActionListener(e -> handleToggleAvailability());
        deleteBtn.addActionListener(e -> handleDelete());
        clearBtn.addActionListener(e -> clearForm());

        btnGrid.add(addBtn);
        btnGrid.add(updateBtn);
        btnGrid.add(restockBtn);
        btnGrid.add(toggleAvailBtn);
        btnGrid.add(deleteBtn);
        btnGrid.add(clearBtn);

        rightCard.add(form, BorderLayout.CENTER);
        rightCard.add(btnGrid, BorderLayout.SOUTH);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, leftCard, rightCard);
        split.setResizeWeight(0.62);
        split.setBorder(BorderFactory.createEmptyBorder());
        add(split, BorderLayout.CENTER);
    }

    private void addRow(JPanel panel, GridBagConstraints gbc, int row, String label, java.awt.Component comp) {
        gbc.gridwidth = 1;
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0.35;
        panel.add(new JLabel(label), gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.65;
        panel.add(comp, gbc);
    }

    public void refreshMenu() {
        try {
            tableModel.setRows(menuService.getAllMenuItems());
        } catch (DatabaseOperationException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Menu Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void populateForm(MenuItem item) {
        this.selectedItem = item;
        if (item == null) {
            return;
        }
        nameField.setText(item.getName());
        categoryCombo.setSelectedItem(item.getCategory());
        descField.setText(item.getDescription());
        priceField.setText(String.valueOf(item.getPrice()));
        stockField.setText(String.valueOf(item.getStockQty()));
        prepField.setText(String.valueOf(item.getPrepMinutes()));
        tagsField.setText(item.getDietaryTagsCsv());
        vegCheck.setSelected(item.isVeg());
        availableCheck.setSelected(Boolean.TRUE.equals(item.getAvailable()));
    }

    private MenuItem buildFromForm(Long existingId) {
        double price = Double.parseDouble(priceField.getText().trim());
        int stock = Integer.parseInt(stockField.getText().trim());
        int prep = Integer.parseInt(prepField.getText().trim());
        boolean available = stock > 0 && availableCheck.isSelected();
        if (stock <= 0) {
            availableCheck.setSelected(false);
        }
        return new MenuItem(
                existingId,
                nameField.getText().trim(),
                (MenuCategory) categoryCombo.getSelectedItem(),
                descField.getText().trim(),
                price,
                stock,
                prep,
                vegCheck.isSelected(),
                available,
                tagsField.getText(),
                null
        );
    }

    private void handleAdd() {
        try {
            MenuItem newItem = buildFromForm(null);
            menuService.addMenuItem(newItem);
            refreshMenu();
            clearForm();
            onMenuChanged.run();
            JOptionPane.showMessageDialog(this, "Menu item added successfully.");
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Enter valid numbers for Price, Stock, and Prep Minutes.",
                    "Validation Error", JOptionPane.WARNING_MESSAGE);
        } catch (DuplicateMenuItemException | IllegalArgumentException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Validation Error", JOptionPane.WARNING_MESSAGE);
        } catch (DatabaseOperationException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void handleUpdate() {
        if (selectedItem == null || selectedItem.getId() == null) {
            JOptionPane.showMessageDialog(this, "Select an existing menu item from the table.");
            return;
        }
        try {
            MenuItem updated = buildFromForm(selectedItem.getId());
            menuService.updateMenuItem(updated);
            refreshMenu();
            onMenuChanged.run();
            JOptionPane.showMessageDialog(this, "Menu item updated.");
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Invalid numeric input.", "Validation Error", JOptionPane.WARNING_MESSAGE);
        } catch (IllegalArgumentException | DatabaseOperationException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Update Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void handleRestock() {
        if (selectedItem == null || selectedItem.getId() == null) {
            JOptionPane.showMessageDialog(this, "Select an item to restock.");
            return;
        }
        long id = selectedItem.getId();
        try {
            menuService.restockItem(id, 10);
            refreshMenu();
            MenuItem refreshed = menuService.getMenuLookupCache().get(id);
            if (refreshed != null) {
                populateForm(refreshed);
            }
            onMenuChanged.run();
        } catch (DatabaseOperationException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Restock Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void handleToggleAvailability() {
        if (selectedItem == null || selectedItem.getId() == null) {
            JOptionPane.showMessageDialog(this, "Select an item first.");
            return;
        }
        boolean targetAvailable = !Boolean.TRUE.equals(selectedItem.getAvailable());
        if (targetAvailable && selectedItem.getStockQty() <= 0) {
            JOptionPane.showMessageDialog(this,
                    "Stock is 0. Click '+10 Stock' or set Stock Qty > 0 before marking Available.",
                    "Restock Required", JOptionPane.WARNING_MESSAGE);
            return;
        }
        try {
            selectedItem.setAvailable(targetAvailable);
            menuService.updateMenuItem(selectedItem);
            refreshMenu();
            populateForm(selectedItem);
            onMenuChanged.run();
        } catch (DatabaseOperationException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Availability Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void handleDelete() {
        if (selectedItem == null || selectedItem.getId() == null) {
            JOptionPane.showMessageDialog(this, "Select an item to delete.");
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(this,
                "Delete '" + selectedItem.getName() + "'?",
                "Confirm Delete", JOptionPane.YES_NO_OPTION);
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            menuService.deleteMenuItem(selectedItem.getId());
            clearForm();
            refreshMenu();
            onMenuChanged.run();
        } catch (DatabaseOperationException ex) {
            JOptionPane.showMessageDialog(this,
                    "Cannot delete item referenced by existing orders (disable Availability instead).",
                    "Delete Restricted", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void clearForm() {
        selectedItem = null;
        menuTable.clearSelection();
        nameField.setText("");
        descField.setText("");
        priceField.setText("");
        stockField.setText("");
        prepField.setText("5");
        tagsField.setText("VEG");
        vegCheck.setSelected(true);
        availableCheck.setSelected(true);
    }
}
