package com.campusbite.model;

import com.campusbite.config.AppConstants;
import com.campusbite.interfaces.Discountable;
import com.campusbite.model.enums.UserRole;
import com.campusbite.util.StringValidator;

/**
 * Student account capable of browsing menus, placing orders, and receiving student discounts.
 *
 * <p>Demonstrates multilevel inheritance ({@code BaseEntity -> User -> StudentUser}),
 * interface implementation ({@link Discountable}), {@code super}, and method overriding.
 */
public class StudentUser extends User implements Discountable {

    private String rollNumber;
    private String department;
    private double walletBalance;

    public StudentUser() {
        super();
        this.walletBalance = 500.0;
    }

    public StudentUser(Long id, String username, String passwordHash, String fullName,
                       String rollNumber, String department, double walletBalance,
                       boolean active, String createdAt) {
        super(id, username, passwordHash, fullName, active, createdAt);
        this.rollNumber = rollNumber;
        this.department = department;
        this.walletBalance = walletBalance;
    }

    @Override
    public UserRole getRole() {
        return UserRole.STUDENT;
    }

    @Override
    public String getDashboardTitle() {
        return AppConstants.APP_NAME + " - " + getRole().getPortalLabel() + " (" + rollNumber + ")";
    }

    @Override
    public int getMaxItemsPerOrder() {
        return 15;
    }

    @Override
    public double getDiscountRate() {
        return AppConstants.STUDENT_COMBO_DISCOUNT;
    }

    @Override
    public void validate() {
        super.validate();
        if (!StringValidator.isValidRollNumber(rollNumber)) {
            throw new IllegalArgumentException("Invalid student roll number: " + rollNumber);
        }
        if (walletBalance < 0) {
            throw new IllegalArgumentException("Wallet balance cannot be negative.");
        }
    }

    public String getRollNumber() {
        return rollNumber;
    }

    public void setRollNumber(String rollNumber) {
        this.rollNumber = rollNumber;
    }

    public String getDepartment() {
        return department;
    }

    public void setDepartment(String department) {
        this.department = department;
    }

    public double getWalletBalance() {
        return walletBalance;
    }

    public void setWalletBalance(double walletBalance) {
        this.walletBalance = walletBalance;
    }

    @Override
    public String toString() {
        return "StudentUser{id=" + id + ", name='" + fullName + "', roll='" + rollNumber + "'}";
    }
}
