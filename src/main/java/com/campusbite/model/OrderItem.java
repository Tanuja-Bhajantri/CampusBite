package com.campusbite.model;

import com.campusbite.interfaces.Payable;

/**
 * Immutable historical line-item snapshot captured when an order is placed.
 */
public class OrderItem {

    private Long id;
    private Long orderId;
    private long menuItemId;
    private String itemNameSnapshot;
    private double unitPriceSnapshot;
    private int quantity;
    private double lineTotal;

    public OrderItem() {
    }

    public OrderItem(long menuItemId, String itemNameSnapshot, double unitPriceSnapshot, int quantity) {
        this.menuItemId = menuItemId;
        this.itemNameSnapshot = itemNameSnapshot;
        this.unitPriceSnapshot = unitPriceSnapshot;
        this.quantity = quantity;
        // Implicit widening: int quantity * double unitPriceSnapshot -> double
        this.lineTotal = Payable.roundCurrency(quantity * unitPriceSnapshot);
    }

    public static OrderItem fromCartItem(CartItem cartItem) {
        MenuItem mi = cartItem.getMenuItem();
        return new OrderItem(mi.getId(), mi.getName(), mi.getPrice(), cartItem.getQuantity());
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getOrderId() {
        return orderId;
    }

    public void setOrderId(Long orderId) {
        this.orderId = orderId;
    }

    public long getMenuItemId() {
        return menuItemId;
    }

    public void setMenuItemId(long menuItemId) {
        this.menuItemId = menuItemId;
    }

    public String getItemNameSnapshot() {
        return itemNameSnapshot;
    }

    public void setItemNameSnapshot(String itemNameSnapshot) {
        this.itemNameSnapshot = itemNameSnapshot;
    }

    public double getUnitPriceSnapshot() {
        return unitPriceSnapshot;
    }

    public void setUnitPriceSnapshot(double unitPriceSnapshot) {
        this.unitPriceSnapshot = unitPriceSnapshot;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    public double getLineTotal() {
        return lineTotal;
    }

    public void setLineTotal(double lineTotal) {
        this.lineTotal = lineTotal;
    }
}
