package com.campusbite.model;

import com.campusbite.interfaces.Payable;

import java.util.Objects;

/**
 * Represents a menu item and its selected quantity inside a student's shopping cart.
 */
public class CartItem {

    private final MenuItem menuItem;
    private int quantity;

    public CartItem(MenuItem menuItem, int quantity) {
        if (menuItem == null) {
            throw new IllegalArgumentException("Menu item cannot be null.");
        }
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be at least 1.");
        }
        this.menuItem = menuItem;
        this.quantity = quantity;
    }

    /**
     * Copy constructor used when snapshotting cart state for undo stack.
     */
    public CartItem(CartItem other) {
        this.menuItem = new MenuItem(other.menuItem);
        this.quantity = other.quantity;
    }

    public MenuItem getMenuItem() {
        return menuItem;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    public double getLineTotal() {
        return Payable.roundCurrency(menuItem.getPrice() * quantity);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof CartItem other)) return false;
        return Objects.equals(menuItem, other.menuItem);
    }

    @Override
    public int hashCode() {
        return Objects.hash(menuItem);
    }
}
