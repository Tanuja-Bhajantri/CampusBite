package com.campusbite.exception;

/**
 * Unchecked (runtime) exception thrown when requested quantity exceeds available canteen stock.
 *
 * <p>Demonstrates Module 3 checked vs unchecked exception types by extending {@link RuntimeException}.
 */
public class InsufficientStockException extends RuntimeException {

    private final String itemName;
    private final int requestedQty;
    private final int availableQty;

    public InsufficientStockException(String itemName, int requestedQty, int availableQty) {
        super(String.format("Insufficient stock for '%s': requested %d, available %d",
                itemName, requestedQty, availableQty));
        this.itemName = itemName;
        this.requestedQty = requestedQty;
        this.availableQty = availableQty;
    }

    public String getItemName() {
        return itemName;
    }

    public int getRequestedQty() {
        return requestedQty;
    }

    public int getAvailableQty() {
        return availableQty;
    }
}
