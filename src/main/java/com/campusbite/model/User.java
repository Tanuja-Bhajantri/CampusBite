package com.campusbite.model;

import com.campusbite.model.enums.UserRole;

/**
 * Abstract base class for campus canteen users ({@link StudentUser} and {@link AdminUser}).
 *
 * <p>Demonstrates Module 1 &amp; 2: encapsulation ({@code private} vs {@code protected}),
 * {@code this} and {@code super} constructors, {@code final} method preventing override,
 * abstract methods, and dynamic method dispatch.
 */
public abstract class User extends BaseEntity {

    private String username;
    private String passwordHash;
    protected String fullName;
    private boolean active;

    protected User() {
        super();
        this.active = true;
    }

    protected User(Long id, String username, String passwordHash, String fullName,
                   boolean active, String createdAt) {
        super(id, createdAt);
        this.username = username;
        this.passwordHash = passwordHash;
        this.fullName = fullName;
        this.active = active;
    }

    /**
     * Declared {@code final} (Module 2) so subclasses cannot alter credential verification.
     */
    public final boolean verifyPassword(String candidateHash) {
        return this.passwordHash != null && this.passwordHash.equals(candidateHash);
    }

    public abstract UserRole getRole();

    public abstract String getDashboardTitle();

    public abstract int getMaxItemsPerOrder();

    @Override
    public void validate() {
        if (username == null || username.trim().length() < 4) {
            throw new IllegalArgumentException("Username must be at least 4 characters.");
        }
        if (fullName == null || fullName.trim().isEmpty()) {
            throw new IllegalArgumentException("Full name is required.");
        }
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
