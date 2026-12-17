package com.campusbite.model;

import com.campusbite.exception.InsufficientStockException;
import com.campusbite.interfaces.Payable;
import com.campusbite.model.enums.MenuCategory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * In-memory shopping cart managing selected items and student favorites.
 *
 * <p>Demonstrates Module 4 (autoboxing/unboxing) and Module 5 collections:
 * {@link HashMap} for O(1) item lookup, {@link HashSet} for favorite item IDs,
 * {@link ArrayList} for table export, {@link LinkedList} for recent action log,
 * {@link TreeMap} for sorted category totals, and {@link Iterator} for safe removal.
 */
public class ShoppingCart {

    private final Map<Long, CartItem> itemsByMenuId = new HashMap<>();
    private final Set<Long> favoriteMenuIds = new HashSet<>();
    private final LinkedList<String> actionHistory = new LinkedList<>();

    public void addItem(MenuItem item, int qty) {
        if (item == null || item.getId() == null) {
            throw new IllegalArgumentException("Menu item and ID are required.");
        }
        if (qty <= 0) {
            throw new IllegalArgumentException("Quantity must be greater than zero.");
        }
        Long itemId = item.getId(); // Autoboxing long -> Long
        CartItem existing = itemsByMenuId.get(itemId);
        int newQty = (existing != null ? existing.getQuantity() : 0) + qty;

        if (!Boolean.TRUE.equals(item.getAvailable()) || newQty > item.getStockQty()) {
            throw new InsufficientStockException(item.getName(), newQty, item.getStockQty());
        }

        if (existing != null) {
            existing.setQuantity(newQty);
        } else {
            itemsByMenuId.put(itemId, new CartItem(item, qty));
        }
        recordHistory("Added " + qty + " x " + item.getName());
    }

    public void updateQuantity(long menuItemId, int newQty) {
        CartItem item = itemsByMenuId.get(menuItemId);
        if (item == null) {
            return;
        }
        if (newQty <= 0) {
            itemsByMenuId.remove(menuItemId);
            recordHistory("Removed " + item.getMenuItem().getName());
            return;
        }
        if (newQty > item.getMenuItem().getStockQty()) {
            throw new InsufficientStockException(
                    item.getMenuItem().getName(), newQty, item.getMenuItem().getStockQty());
        }
        item.setQuantity(newQty);
        recordHistory("Updated " + item.getMenuItem().getName() + " qty to " + newQty);
    }

    public void removeItem(long menuItemId) {
        CartItem removed = itemsByMenuId.remove(menuItemId);
        if (removed != null) {
            recordHistory("Removed " + removed.getMenuItem().getName());
        }
    }

    /**
     * Removes unavailable or zero-stock items safely using an explicit {@link Iterator}.
     */
    public int removeUnavailableItems() {
        int removedCount = 0;
        Iterator<Map.Entry<Long, CartItem>> iterator = itemsByMenuId.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<Long, CartItem> entry = iterator.next();
            MenuItem mi = entry.getValue().getMenuItem();
            if (!mi.isOrderable() || entry.getValue().getQuantity() > mi.getStockQty()) {
                iterator.remove();
                removedCount++;
                recordHistory("Auto-removed unavailable: " + mi.getName());
            }
        }
        return removedCount;
    }

    /**
     * Returns sorted category-wise subtotals using {@link TreeMap}.
     */
    public Map<MenuCategory, Double> getCategoryTotals() {
        Map<MenuCategory, Double> totals = new TreeMap<>();
        for (CartItem cartItem : itemsByMenuId.values()) {
            MenuCategory cat = cartItem.getMenuItem().getCategory();
            double current = totals.getOrDefault(cat, 0.0); // Unboxing Double -> double
            totals.put(cat, Payable.roundCurrency(current + cartItem.getLineTotal()));
        }
        return totals;
    }

    public List<CartItem> getItemsAsList() {
        return new ArrayList<>(itemsByMenuId.values());
    }

    public Map<Long, Integer> createSnapshot() {
        Map<Long, Integer> snap = new HashMap<>();
        for (Map.Entry<Long, CartItem> e : itemsByMenuId.entrySet()) {
            snap.put(e.getKey(), e.getValue().getQuantity());
        }
        return snap;
    }

    public void restoreFromSnapshot(Map<Long, Integer> snapshot, Map<Long, MenuItem> menuLookup) {
        itemsByMenuId.clear();
        if (snapshot == null || menuLookup == null) {
            return;
        }
        for (Map.Entry<Long, Integer> e : snapshot.entrySet()) {
            MenuItem mi = menuLookup.get(e.getKey());
            if (mi != null && e.getValue() != null && e.getValue() > 0) {
                itemsByMenuId.put(e.getKey(), new CartItem(mi, e.getValue()));
            }
        }
        recordHistory("Restored cart via Undo");
    }

    public double calculateSubtotal() {
        double sum = 0.0;
        for (CartItem item : itemsByMenuId.values()) {
            sum += item.getLineTotal();
        }
        return Payable.roundCurrency(sum);
    }

    public int getItemQuantity(long menuItemId) {
        CartItem existing = itemsByMenuId.get(menuItemId);
        return existing != null ? existing.getQuantity() : 0;
    }

    public int getTotalItemCount() {
        int count = 0;
        for (CartItem item : itemsByMenuId.values()) {
            count += item.getQuantity();
        }
        return count;
    }

    public boolean isEmpty() {
        return itemsByMenuId.isEmpty();
    }

    public void clear() {
        itemsByMenuId.clear();
        recordHistory("Cleared cart");
    }

    public boolean toggleFavorite(long menuItemId) {
        if (favoriteMenuIds.contains(menuItemId)) {
            favoriteMenuIds.remove(menuItemId);
            return false;
        }
        favoriteMenuIds.add(menuItemId);
        return true;
    }

    public Set<Long> getFavoriteMenuIds() {
        return new HashSet<>(favoriteMenuIds);
    }

    public List<String> getActionHistory() {
        return new LinkedList<>(actionHistory);
    }

    private void recordHistory(String message) {
        actionHistory.addFirst(message);
        if (actionHistory.size() > 20) {
            actionHistory.removeLast();
        }
    }
}
