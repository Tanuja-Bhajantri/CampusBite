package com.campusbite.service.payment;

import com.campusbite.model.StudentUser;
import com.campusbite.model.enums.PaymentMethod;

/**
 * Cash-at-counter payment strategy (payment marked PENDING until collected at counter, or SUCCESS on pay).
 */
public class CashCounterPayment extends AbstractPayment {

    @Override
    public PaymentMethod getMethod() {
        return PaymentMethod.CASH_COUNTER;
    }

    @Override
    protected String processPayment(StudentUser student, double amount) {
        // Cash orders are verified at the pickup counter booth
        return "PENDING";
    }

    @Override
    protected String generateReferencePrefix() {
        return "CASH";
    }
}
