package com.campusbite.service.payment;

import com.campusbite.model.PaymentRecord;
import com.campusbite.model.StudentUser;
import com.campusbite.model.enums.PaymentMethod;

/**
 * Payment strategy contract demonstrating Module 2 interfaces and runtime polymorphism.
 */
public interface PaymentStrategy {

    PaymentMethod getMethod();

    PaymentRecord pay(StudentUser student, double amount);
}
