package com.campusbite.model;

import com.campusbite.model.enums.PaymentMethod;

/**
 * Persisted payment transaction record linked to an {@link Order} in the {@code payments} table.
 */
public class PaymentRecord extends BaseEntity {

    private long orderId;
    private PaymentMethod paymentMethod;
    private double amountPaid;
    private String paymentStatus;
    private String transactionRef;
    private String paidAt;

    public PaymentRecord() {
        super();
        this.paymentStatus = "SUCCESS";
        this.paidAt = this.createdAt;
    }

    public PaymentRecord(long orderId, PaymentMethod paymentMethod, double amountPaid,
                         String paymentStatus, String transactionRef) {
        this();
        this.orderId = orderId;
        this.paymentMethod = paymentMethod;
        this.amountPaid = amountPaid;
        this.paymentStatus = paymentStatus;
        this.transactionRef = transactionRef;
    }

    @Override
    public void validate() {
        if (orderId <= 0) {
            throw new IllegalArgumentException("Payment must reference a valid order ID.");
        }
        if (amountPaid < 0) {
            throw new IllegalArgumentException("Paid amount cannot be negative.");
        }
        if (paymentMethod == null) {
            throw new IllegalArgumentException("Payment method is required.");
        }
    }

    public long getOrderId() {
        return orderId;
    }

    public void setOrderId(long orderId) {
        this.orderId = orderId;
    }

    public PaymentMethod getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(PaymentMethod paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public double getAmountPaid() {
        return amountPaid;
    }

    public void setAmountPaid(double amountPaid) {
        this.amountPaid = amountPaid;
    }

    public String getPaymentStatus() {
        return paymentStatus;
    }

    public void setPaymentStatus(String paymentStatus) {
        this.paymentStatus = paymentStatus;
    }

    public String getTransactionRef() {
        return transactionRef;
    }

    public void setTransactionRef(String transactionRef) {
        this.transactionRef = transactionRef;
    }

    public String getPaidAt() {
        return paidAt;
    }

    public void setPaidAt(String paidAt) {
        this.paidAt = paidAt;
    }
}
