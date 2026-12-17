package com.campusbite.service.payment;

import com.campusbite.model.StudentUser;
import com.campusbite.model.enums.PaymentMethod;

/**
 * UPI instant payment strategy.
 */
public class UpiPayment extends AbstractPayment {

    @Override
    public PaymentMethod getMethod() {
        return PaymentMethod.UPI;
    }

    @Override
    protected String processPayment(StudentUser student, double amount) {
        // Simulated instant UPI gateway confirmation
        return "SUCCESS";
    }

    @Override
    protected String generateReferencePrefix() {
        return "UPI";
    }
}
