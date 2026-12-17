package com.campusbite;

import com.campusbite.model.PaymentRecord;
import com.campusbite.model.StudentUser;
import com.campusbite.model.enums.PaymentMethod;
import com.campusbite.service.payment.CashCounterPayment;
import com.campusbite.service.payment.PaymentFactory;
import com.campusbite.service.payment.PaymentStrategy;
import com.campusbite.service.payment.UpiPayment;
import com.campusbite.service.payment.WalletPayment;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests polymorphic payment strategies and runtime method dispatch.
 */
class PaymentStrategyTest {

    @Test
    void testPolymorphicPaymentStrategies() {
        StudentUser student = new StudentUser(1L, "student1", "hash", "Aarav Patel",
                "CS202501", "CSE", 500.0, true, null);

        PaymentStrategy wallet = PaymentFactory.create(PaymentMethod.CAMPUS_WALLET);
        PaymentStrategy upi = PaymentFactory.create(PaymentMethod.UPI);
        PaymentStrategy cash = PaymentFactory.create(PaymentMethod.CASH_COUNTER);

        assertInstanceOf(WalletPayment.class, wallet);
        assertInstanceOf(UpiPayment.class, upi);
        assertInstanceOf(CashCounterPayment.class, cash);

        PaymentRecord walletRec = wallet.pay(student, 120.0);
        assertEquals("SUCCESS", walletRec.getPaymentStatus());
        assertTrue(walletRec.getTransactionRef().startsWith("WLT-"));

        PaymentRecord upiRec = upi.pay(student, 120.0);
        assertEquals("SUCCESS", upiRec.getPaymentStatus());
        assertTrue(upiRec.getTransactionRef().startsWith("UPI-"));

        PaymentRecord cashRec = cash.pay(student, 120.0);
        assertEquals("PENDING", cashRec.getPaymentStatus());
        assertTrue(cashRec.getTransactionRef().startsWith("CASH-"));
    }

    @Test
    void testWalletPaymentRejectsInsufficientBalance() {
        StudentUser lowBalanceStudent = new StudentUser(1L, "student1", "hash", "Aarav Patel",
                "CS202501", "CSE", 50.0, true, null);
        PaymentStrategy wallet = PaymentFactory.create(PaymentMethod.CAMPUS_WALLET);
        assertThrows(IllegalStateException.class, () -> wallet.pay(lowBalanceStudent, 200.0));
    }
}
