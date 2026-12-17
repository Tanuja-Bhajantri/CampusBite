package com.campusbite.service.payment;

import com.campusbite.model.StudentUser;
import com.campusbite.model.enums.PaymentMethod;

/**
 * Campus Wallet payment strategy validating available student wallet balance.
 */
public class WalletPayment extends AbstractPayment {

    @Override
    public PaymentMethod getMethod() {
        return PaymentMethod.CAMPUS_WALLET;
    }

    @Override
    protected String processPayment(StudentUser student, double amount) {
        if (student.getWalletBalance() < amount) {
            throw new IllegalStateException(
                    String.format("Insufficient Campus Wallet balance: available %.2f, required %.2f",
                            student.getWalletBalance(), amount));
        }
        return "SUCCESS";
    }

    @Override
    protected String generateReferencePrefix() {
        return "WLT";
    }
}
