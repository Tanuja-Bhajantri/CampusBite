package com.campusbite.model;

import com.campusbite.config.AppConstants;
import com.campusbite.model.enums.UserRole;

/**
 * Canteen staff/administrator account managing menu items, token queues, and reports.
 *
 * <p>Demonstrates hierarchical inheritance alongside {@link StudentUser}.
 */
public class AdminUser extends User {

    private String staffId;
    private byte counterBooth;

    public AdminUser() {
        super();
        this.counterBooth = AppConstants.DEFAULT_COUNTER_BOOTH;
    }

    public AdminUser(Long id, String username, String passwordHash, String fullName,
                     String staffId, byte counterBooth, boolean active, String createdAt) {
        super(id, username, passwordHash, fullName, active, createdAt);
        this.staffId = staffId;
        this.counterBooth = counterBooth;
    }

    @Override
    public UserRole getRole() {
        return UserRole.ADMIN;
    }

    @Override
    public String getDashboardTitle() {
        return AppConstants.APP_NAME + " - " + getRole().getPortalLabel() + " [Booth #" + counterBooth + "]";
    }

    @Override
    public int getMaxItemsPerOrder() {
        return 50;
    }

    @Override
    public void validate() {
        super.validate();
        if (staffId == null || staffId.trim().isEmpty()) {
            throw new IllegalArgumentException("Admin staff ID is required.");
        }
    }

    public String getStaffId() {
        return staffId;
    }

    public void setStaffId(String staffId) {
        this.staffId = staffId;
    }

    public byte getCounterBooth() {
        return counterBooth;
    }

    public void setCounterBooth(byte counterBooth) {
        this.counterBooth = counterBooth;
    }

    @Override
    public String toString() {
        return "AdminUser{id=" + id + ", name='" + fullName + "', staffId='" + staffId + "'}";
    }
}
