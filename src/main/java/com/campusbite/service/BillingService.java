package com.campusbite.service;

import com.campusbite.config.AppConstants;
import com.campusbite.interfaces.Payable;
import com.campusbite.model.Order;
import com.campusbite.model.OrderItem;
import com.campusbite.model.enums.MenuCategory;
import com.campusbite.model.enums.OrderStatus;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Billing calculation and sales analytics service.
 *
 * <p>Demonstrates Module 1 method overloading ({@code calculateTotal}),
 * 1D arrays ({@code int[24]} hourly order counts), and {@link TreeMap} sorted analytics.
 */
public class BillingService {

    /**
     * Overloaded billing 1: subtotal with default GST and no discount.
     */
    public double calculateTotal(double subtotal) {
        return calculateTotal(subtotal, 0.0, AppConstants.GST_RATE);
    }

    /**
     * Overloaded billing 2: subtotal with custom discount rate and default GST.
     */
    public double calculateTotal(double subtotal, double discountRate) {
        return calculateTotal(subtotal, discountRate, AppConstants.GST_RATE);
    }

    /**
     * Overloaded billing 3: subtotal, custom discount rate, and custom tax rate.
     */
    public double calculateTotal(double subtotal, double discountRate, double taxRate) {
        if (subtotal <= 0) {
            return 0.0;
        }
        double discount = Payable.roundCurrency(subtotal * Math.max(0.0, discountRate));
        double taxable = Math.max(0.0, subtotal - discount);
        double tax = Payable.roundCurrency(taxable * Math.max(0.0, taxRate));
        return Payable.roundCurrency(taxable + tax);
    }

    public double calculateDiscountAmount(double subtotal, double discountRate) {
        if (subtotal <= 0 || discountRate <= 0) {
            return 0.0;
        }
        return Payable.roundCurrency(subtotal * discountRate);
    }

    public double calculateTaxAmount(double taxableAmount) {
        return Payable.roundCurrency(Math.max(0.0, taxableAmount) * AppConstants.GST_RATE);
    }

    /**
     * Computes sorted category-wise revenue from orders using {@link TreeMap}.
     */
    public Map<MenuCategory, Double> calculateRevenueByCategory(List<Order> orders,
                                                                Map<Long, MenuCategory> itemCategories) {
        Map<MenuCategory, Double> revenueMap = new TreeMap<>();
        for (MenuCategory cat : MenuCategory.values()) {
            revenueMap.put(cat, 0.0);
        }
        if (orders == null) {
            return revenueMap;
        }
        for (Order order : orders) {
            if (order.getStatus() == OrderStatus.CANCELLED) {
                continue;
            }
            for (OrderItem line : order.getItems()) {
                MenuCategory cat = itemCategories.getOrDefault(line.getMenuItemId(), MenuCategory.SNACKS);
                double current = revenueMap.getOrDefault(cat, 0.0);
                revenueMap.put(cat, Payable.roundCurrency(current + line.getLineTotal()));
            }
        }
        return revenueMap;
    }

    /**
     * Computes hourly order counts using a 24-element 1D primitive array.
     */
    public int[] calculateHourlyOrderCounts(List<Order> orders) {
        int[] hourlyCounts = new int[24];
        if (orders == null) {
            return hourlyCounts;
        }
        for (Order order : orders) {
            String placedAt = order.getCreatedAt();
            if (placedAt != null && placedAt.length() >= 13) {
                try {
                    int hour = Integer.parseInt(placedAt.substring(11, 13));
                    if (hour >= 0 && hour < 24) {
                        hourlyCounts[hour]++;
                    }
                } catch (NumberFormatException ignored) {
                    // Ignore malformed timestamp entries safely
                }
            }
        }
        return hourlyCounts;
    }

    public double calculateTotalRevenue(List<Order> orders) {
        double total = 0.0;
        if (orders == null) {
            return total;
        }
        for (Order order : orders) {
            if (order.getStatus() != OrderStatus.CANCELLED) {
                total += order.getGrandTotal();
            }
        }
        return Payable.roundCurrency(total);
    }
}
