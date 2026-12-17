package com.campusbite.service;

import com.campusbite.config.SecurityConstants;
import com.campusbite.dao.UserDAO;
import com.campusbite.exception.DatabaseOperationException;
import com.campusbite.exception.InvalidCredentialsException;
import com.campusbite.model.StudentUser;
import com.campusbite.model.User;
import com.campusbite.util.PasswordUtil;
import com.campusbite.util.StringValidator;

import java.util.Optional;

/**
 * Handles student/admin login, student self-registration, and session management.
 */
public class AuthenticationService {

    private final UserDAO userDAO;

    public AuthenticationService() {
        this(new UserDAO());
    }

    public AuthenticationService(UserDAO userDAO) {
        this.userDAO = userDAO;
    }

    public User login(String username, char[] rawPassword)
            throws InvalidCredentialsException, DatabaseOperationException {
        if (!StringValidator.isNotBlank(username) || rawPassword == null || rawPassword.length == 0) {
            throw new InvalidCredentialsException("Username and password are required.");
        }

        Optional<User> userOpt = userDAO.findByUsername(username.trim());
        if (userOpt.isEmpty()) {
            throw new InvalidCredentialsException("No account found for username: " + username);
        }

        User user = userOpt.get();
        if (!user.isActive()) {
            throw new InvalidCredentialsException("This account has been deactivated.");
        }

        String candidateHash = PasswordUtil.hash(new String(rawPassword));
        if (!user.verifyPassword(candidateHash)) {
            throw new InvalidCredentialsException("Incorrect password for user: " + username);
        }

        SessionManager.setCurrentUser(user);
        return user;
    }

    public StudentUser registerStudent(String username, char[] rawPassword, String fullName,
                                       String rollNumber, String department)
            throws InvalidCredentialsException, DatabaseOperationException {
        if (!StringValidator.isNotBlank(username)
                || username.trim().length() < SecurityConstants.MIN_USERNAME_LENGTH) {
            throw new InvalidCredentialsException(
                    "Username must be at least " + SecurityConstants.MIN_USERNAME_LENGTH + " characters.");
        }
        if (!StringValidator.isValidPassword(rawPassword)) {
            throw new InvalidCredentialsException(
                    "Password must be at least 6 characters and include both letters and digits.");
        }
        if (!StringValidator.isValidRollNumber(rollNumber)) {
            throw new InvalidCredentialsException("Roll number must start with letters (e.g., CS202501).");
        }
        if (userDAO.findByUsername(username).isPresent()) {
            throw new InvalidCredentialsException("Username already exists: " + username);
        }

        StudentUser student = new StudentUser(
                null,
                username.trim(),
                PasswordUtil.hash(new String(rawPassword)),
                fullName.trim(),
                rollNumber.trim().toUpperCase(),
                StringValidator.isNotBlank(department) ? department.trim() : "General",
                500.00,
                true,
                null
        );
        return (StudentUser) userDAO.save(student);
    }

    public User refreshCurrentUser() throws DatabaseOperationException {
        User current = SessionManager.getCurrentUser();
        if (current == null || current.getId() == null) {
            return null;
        }
        Optional<User> fresh = userDAO.findById(current.getId());
        fresh.ifPresent(SessionManager::setCurrentUser);
        return fresh.orElse(current);
    }

    public void logout() {
        SessionManager.clearSession();
    }
}
