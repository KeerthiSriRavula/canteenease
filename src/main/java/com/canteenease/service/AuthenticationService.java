package com.canteenease.service;

import com.canteenease.dao.UserDAO;
import com.canteenease.model.User;
import com.canteenease.util.AppException;
import com.canteenease.util.PasswordUtil;
import com.canteenease.util.ValidationUtil;
import jakarta.servlet.http.HttpServletResponse;

import java.sql.SQLException;
import java.util.Optional;

/**
 * Handles student registration, login verification, and user lookups.
 */
public class AuthenticationService {

    private final UserDAO userDAO;

    public AuthenticationService() {
        this(new UserDAO());
    }

    public AuthenticationService(UserDAO userDAO) {
        this.userDAO = userDAO;
    }

    /**
     * Registers a new student account. Any role field sent by the client is ignored;
     * public registration always creates a STUDENT account.
     */
    public User registerStudent(String fullName, String email, String password,
                                String studentRegistrationNumber, String department) {
        if (ValidationUtil.isBlank(fullName) || fullName.trim().length() < 2) {
            throw new AppException(HttpServletResponse.SC_BAD_REQUEST,
                    "Full name must be at least 2 characters.");
        }
        if (ValidationUtil.isBlank(email) || !ValidationUtil.isValidEmail(email)) {
            throw new AppException(HttpServletResponse.SC_BAD_REQUEST,
                    "Please enter a valid email address.");
        }
        if (password == null || password.length() < 6) {
            throw new AppException(HttpServletResponse.SC_BAD_REQUEST,
                    "Password must be at least 6 characters long.");
        }

        String normalizedEmail = email.trim().toLowerCase();
        try {
            if (userDAO.existsByEmail(normalizedEmail)) {
                throw new AppException(HttpServletResponse.SC_CONFLICT,
                        "An account with this email already exists.");
            }

            User user = new User();
            user.setFullName(fullName.trim());
            user.setEmail(normalizedEmail);
            user.setPasswordHash(PasswordUtil.hashPassword(password));
            user.setStudentRegistrationNumber(ValidationUtil.trimOrNull(studentRegistrationNumber));
            user.setDepartment(ValidationUtil.trimOrNull(department));
            user.setRole("STUDENT");
            user.setAccountStatus("ACTIVE");

            return userDAO.createStudent(user);
        } catch (SQLException e) {
            throw new AppException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Database error during registration: " + e.getMessage());
        }
    }

    /**
     * Authenticates either a STUDENT or STAFF user using BCrypt password verification.
     */
    public User login(String email, String password) {
        if (ValidationUtil.isBlank(email) || ValidationUtil.isBlank(password)) {
            throw new AppException(HttpServletResponse.SC_BAD_REQUEST,
                    "Email and password are required.");
        }

        String normalizedEmail = email.trim().toLowerCase();
        try {
            Optional<User> optUser = userDAO.findByEmail(normalizedEmail);
            if (optUser.isEmpty()) {
                throw new AppException(HttpServletResponse.SC_UNAUTHORIZED,
                        "Invalid email or password.");
            }

            User user = optUser.get();
            if (!"ACTIVE".equalsIgnoreCase(user.getAccountStatus())) {
                throw new AppException(HttpServletResponse.SC_FORBIDDEN,
                        "Your account is inactive. Please contact canteen administration.");
            }

            if (!PasswordUtil.verifyPassword(password, user.getPasswordHash())) {
                throw new AppException(HttpServletResponse.SC_UNAUTHORIZED,
                        "Invalid email or password.");
            }

            return user;
        } catch (SQLException e) {
            throw new AppException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Database error during login: " + e.getMessage());
        }
    }

    public User getUserById(int userId) {
        try {
            return userDAO.findById(userId)
                    .orElseThrow(() -> new AppException(HttpServletResponse.SC_NOT_FOUND, "User not found."));
        } catch (SQLException e) {
            throw new AppException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Database error while fetching user: " + e.getMessage());
        }
    }
}
