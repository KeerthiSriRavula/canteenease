package com.canteenease.dao;

import com.canteenease.model.User;
import com.canteenease.util.DBUtil;

import java.sql.*;
import java.util.Optional;

/**
 * Data Access Object for the `users` table.
 */
public class UserDAO {

    private static final String SELECT_COLUMNS =
            "user_id, full_name, email, password_hash, student_registration_number, " +
            "department, role, account_status, created_at";

    public Optional<User> findByEmail(String email) throws SQLException {
        String sql = "SELECT " + SELECT_COLUMNS + " FROM users WHERE email = ?";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        }
        return Optional.empty();
    }

    public Optional<User> findById(int userId) throws SQLException {
        String sql = "SELECT " + SELECT_COLUMNS + " FROM users WHERE user_id = ?";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        }
        return Optional.empty();
    }

    public boolean existsByEmail(String email) throws SQLException {
        String sql = "SELECT 1 FROM users WHERE email = ?";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /**
     * Inserts a new STUDENT account. Role is hardcoded to 'STUDENT' in SQL
     * so public registration can never elevate privileges.
     */
    public User createStudent(User user) throws SQLException {
        String sql = "INSERT INTO users " +
                "(full_name, email, password_hash, student_registration_number, department, role, account_status) " +
                "VALUES (?, ?, ?, ?, ?, 'STUDENT', 'ACTIVE')";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, user.getFullName());
            ps.setString(2, user.getEmail());
            ps.setString(3, user.getPasswordHash());
            ps.setString(4, user.getStudentRegistrationNumber());
            ps.setString(5, user.getDepartment());
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    int generatedId = keys.getInt(1);
                    return findById(generatedId).orElseThrow(
                            () -> new SQLException("Failed to load newly created user."));
                }
            }
            throw new SQLException("Creating user failed, no ID obtained.");
        }
    }

    private User mapRow(ResultSet rs) throws SQLException {
        User user = new User();
        user.setUserId(rs.getInt("user_id"));
        user.setFullName(rs.getString("full_name"));
        user.setEmail(rs.getString("email"));
        user.setPasswordHash(rs.getString("password_hash"));
        user.setStudentRegistrationNumber(rs.getString("student_registration_number"));
        user.setDepartment(rs.getString("department"));
        user.setRole(rs.getString("role"));
        user.setAccountStatus(rs.getString("account_status"));
        user.setCreatedAt(rs.getTimestamp("created_at"));
        return user;
    }
}
