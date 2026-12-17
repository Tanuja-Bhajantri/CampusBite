package com.campusbite.service;

import com.campusbite.model.User;

/**
 * Holds the currently authenticated user session in memory.
 *
 * <p>Demonstrates Module 1 object reference variables and releasing references
 * ({@code currentUser = null}) on logout so unused session objects are eligible for GC.
 */
public final class SessionManager {

    private static User currentUser;

    private SessionManager() {
    }

    public static synchronized void setCurrentUser(User user) {
        currentUser = user;
    }

    public static synchronized User getCurrentUser() {
        return currentUser;
    }

    public static synchronized boolean isLoggedIn() {
        return currentUser != null;
    }

    public static synchronized void clearSession() {
        currentUser = null;
    }
}
