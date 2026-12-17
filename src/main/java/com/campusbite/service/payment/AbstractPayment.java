package com.campusbite.service.payment;

import com.campusbite.interfaces.Payable;
import com.campusbite.model.PaymentRecord;
import com.campusbite.model.StudentUser;

import java.util.UUID;

/**
 * Abstract payment processor using the Template Method pattern.
 *
 * <p>Demonstrates Module 2: abstract classes, {@link PaymentStrategy} interface implementation,
 * method overriding in concrete subclasses, and dynamic method dispatch.
 */
public abstract class AbstractPayment implements PaymentStrategy {

    @Override
    public final PaymentRecord pay(StudentUser student, double amount) {
        if (student == null) {
            throw new IllegalArgumentException("Student account is required for payment.");
        }
        double rounded = Payable.roundCurrency(amount);
        if (rounded <= 0) {
            throw new IllegalArgumentException("Payment amount must be greater than zero.");
        }
        String status = processPayment(student, rounded);
        String ref = generateReferencePrefix() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        return new PaymentRecord(0L, getMethod(), rounded, status, ref);
    }

    protected abstract String processPayment(StudentUser student, double amount);

    protected abstract String generateReferencePrefix();
}
