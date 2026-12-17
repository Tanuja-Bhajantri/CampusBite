package com.campusbite.service;

import com.campusbite.config.AppConstants;
import com.campusbite.exception.EmptyCartException;
import com.campusbite.model.MenuItem;
import com.campusbite.model.ShoppingCart;
import com.campusbite.util.GenericStack;

import java.util.Map;

/**
 * Manages the student's active {@link ShoppingCart} and an undo history backed by
 * {@link GenericStack} (LIFO stack application).
 */
public class CartService {

    private final ShoppingCart cart = new ShoppingCart();
    private final GenericStack<Map<Long, Integer>> undoStack =
            new GenericStack<>(AppConstants.MAX_CART_UNDO_HISTORY);

    public void addItem(MenuItem item, int quantity) {
        pushUndoSnapshot();
        cart.addItem(item, quantity);
    }

    public void updateQuantity(long menuItemId, int newQuantity) {
        pushUndoSnapshot();
        cart.updateQuantity(menuItemId, newQuantity);
    }

    /**
     * Sets an exact target quantity for a menu item without creating duplicate cart entries.
     * Passing {@code 0} removes the item from the cart; negative values are rejected.
     */
    public void setItemQuantity(MenuItem item, int targetQuantity) {
        if (item == null || item.getId() == null) {
            throw new IllegalArgumentException("Menu item and ID are required.");
        }
        if (targetQuantity < 0) {
            throw new IllegalArgumentException("Quantity cannot be negative.");
        }
        int current = cart.getItemQuantity(item.getId());
        if (targetQuantity == current) {
            return;
        }
        if (current == 0 && targetQuantity > 0) {
            addItem(item, targetQuantity);
        } else {
            updateQuantity(item.getId(), targetQuantity);
        }
    }

    public int getItemQuantity(long menuItemId) {
        return cart.getItemQuantity(menuItemId);
    }

    public void removeItem(long menuItemId) {
        pushUndoSnapshot();
        cart.removeItem(menuItemId);
    }

    public int removeUnavailableItems() {
        pushUndoSnapshot();
        return cart.removeUnavailableItems();
    }

    public void undoLastAction(Map<Long, MenuItem> menuLookup) throws EmptyCartException {
        if (undoStack.isEmpty()) {
            throw new EmptyCartException("Nothing to undo in cart history.");
        }
        Map<Long, Integer> previousState = undoStack.pop();
        cart.restoreFromSnapshot(previousState, menuLookup);
    }

    public boolean canUndo() {
        return !undoStack.isEmpty();
    }

    public int getUndoDepth() {
        return undoStack.size();
    }

    public ShoppingCart getCart() {
        return cart;
    }

    public void clearCart() {
        cart.clear();
        undoStack.clear();
    }

    private void pushUndoSnapshot() {
        undoStack.push(cart.createSnapshot());
    }
}
