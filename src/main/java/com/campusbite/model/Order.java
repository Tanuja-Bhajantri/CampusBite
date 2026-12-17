package com.campusbite.model;

import com.campusbite.config.AppConstants;
import com.campusbite.exception.InvalidOrderStateException;
import com.campusbite.interfaces.Payable;
import com.campusbite.interfaces.Printable;
import com.campusbite.model.enums.OrderStatus;
import com.campusbite.model.enums.PaymentMethod;
import com.campusbite.util.StringValidator;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Represents a placed canteen order.
 *
 * <p>Demonstrates multiple interface implementation ({@link Payable} and {@link Printable}),
 * {@link ArrayList} aggregation of {@link OrderItem}, and state transition validation.
 */
public class Order extends BaseEntity implements Payable, Printable {

    private long studentId;
    private String studentName;
    private final List<OrderItem> items = new ArrayList<>();
    private double subtotal;
    private double discountAmount;
    private double taxAmount;
    private double grandTotal;
    private PaymentMethod paymentMethod;
    private OrderStatus status;
    private String updatedAt;

    public Order() {
        super();
        this.status = OrderStatus.PLACED;
        this.paymentMethod = PaymentMethod.UPI;
        this.updatedAt = this.createdAt;
    }

    public Order(long studentId, String studentName, PaymentMethod paymentMethod) {
        this();
        this.studentId = studentId;
        this.studentName = studentName;
        this.paymentMethod = paymentMethod;
    }

    public void addItem(OrderItem item) {
        if (item == null) {
            throw new IllegalArgumentException("Order item cannot be null.");
        }
        items.add(item);
        recalculateTotals(0.0);
    }

    public void recalculateTotals(double discountRate) {
        this.subtotal = calculateSubtotal();
        this.discountAmount = Payable.roundCurrency(this.subtotal * Math.max(0.0, discountRate));
        double taxable = Math.max(0.0, this.subtotal - this.discountAmount);
        this.taxAmount = calculateTax(taxable); // Uses Payable default method
        this.grandTotal = Payable.roundCurrency(taxable + this.taxAmount);
    }

    @Override
    public double calculateSubtotal() {
        double sum = 0.0;
        for (OrderItem item : items) {
            sum += item.getLineTotal();
        }
        return Payable.roundCurrency(sum);
    }

    @Override
    public double calculateGrandTotal() {
        return grandTotal;
    }

    public void transitionStatus(OrderStatus nextStatus) throws InvalidOrderStateException {
        if (!status.canTransitionTo(nextStatus)) {
            throw new InvalidOrderStateException(
                    "Cannot transition order #" + id + " from " + status + " to " + nextStatus);
        }
        this.status = nextStatus;
        this.updatedAt = LocalDateTime.now().format(TIMESTAMP_FMT);
    }

    @Override
    public String formatForReceipt() {
        StringBuilder sb = new StringBuilder();
        sb.append(getHeaderBanner()).append('\n');
        sb.append("Order ID  : ").append(id != null ? id : "NEW").append('\n');
        sb.append("Student   : ").append(studentName != null ? studentName : "Student #" + studentId).append('\n');
        sb.append("Placed At : ").append(createdAt).append('\n');
        sb.append("Payment   : ").append(paymentMethod != null ? paymentMethod.getDisplayName() : "-").append('\n');
        sb.append(Printable.repeatDash(44)).append('\n');
        sb.append(String.format("%-20s %4s %8s %9s%n", "Item", "Qty", "Rate", "Total"));
        sb.append(Printable.repeatDash(44)).append('\n');
        for (OrderItem item : items) {
            sb.append(String.format("%-20s %4d %8.2f %9.2f%n",
                    StringValidator.truncateWithGetChars(item.getItemNameSnapshot(), 20),
                    item.getQuantity(),
                    item.getUnitPriceSnapshot(),
                    item.getLineTotal()));
        }
        sb.append(Printable.repeatDash(44)).append('\n');
        sb.append(String.format("%-26s %c%10.2f%n", "Subtotal", AppConstants.CURRENCY_SYMBOL, subtotal));
        sb.append(String.format("%-26s-%c%10.2f%n", "Discount", AppConstants.CURRENCY_SYMBOL, discountAmount));
        sb.append(String.format("%-26s %c%10.2f%n", "GST (5%)", AppConstants.CURRENCY_SYMBOL, taxAmount));
        sb.append(getFooterLine(grandTotal)).append('\n');
        sb.append(Printable.repeatDash(44)).append('\n');
        return sb.toString();
    }

    @Override
    public void validate() {
        if (studentId <= 0) {
            throw new IllegalArgumentException("Valid student ID is required.");
        }
        if (items.isEmpty()) {
            throw new IllegalArgumentException("Order must contain at least one item.");
        }
    }

    public long getStudentId() {
        return studentId;
    }

    public void setStudentId(long studentId) {
        this.studentId = studentId;
    }

    public String getStudentName() {
        return studentName;
    }

    public void setStudentName(String studentName) {
        this.studentName = studentName;
    }

    public List<OrderItem> getItems() {
        return new ArrayList<>(items);
    }

    public void setItems(List<OrderItem> orderItems) {
        this.items.clear();
        if (orderItems != null) {
            this.items.addAll(orderItems);
        }
    }

    public double getSubtotal() {
        return subtotal;
    }

    public void setSubtotal(double subtotal) {
        this.subtotal = subtotal;
    }

    public double getDiscountAmount() {
        return discountAmount;
    }

    public void setDiscountAmount(double discountAmount) {
        this.discountAmount = discountAmount;
    }

    public double getTaxAmount() {
        return taxAmount;
    }

    public void setTaxAmount(double taxAmount) {
        this.taxAmount = taxAmount;
    }

    public double getGrandTotal() {
        return grandTotal;
    }

    public void setGrandTotal(double grandTotal) {
        this.grandTotal = grandTotal;
    }

    public PaymentMethod getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(PaymentMethod paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public void setStatus(OrderStatus status) {
        this.status = status;
    }

    public String getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(String updatedAt) {
        this.updatedAt = updatedAt;
    }
}
