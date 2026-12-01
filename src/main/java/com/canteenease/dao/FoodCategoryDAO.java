package com.canteenease.dao;

import com.canteenease.model.FoodCategory;
import com.canteenease.util.DBUtil;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Data Access Object for the `food_categories` table.
 */
public class FoodCategoryDAO {

    public List<FoodCategory> findAll() throws SQLException {
        String sql = "SELECT category_id, category_name, description FROM food_categories ORDER BY category_id ASC";
        List<FoodCategory> categories = new ArrayList<>();
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                categories.add(mapRow(rs));
            }
        }
        return categories;
    }

    public Optional<FoodCategory> findById(int categoryId) throws SQLException {
        String sql = "SELECT category_id, category_name, description FROM food_categories WHERE category_id = ?";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, categoryId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        }
        return Optional.empty();
    }

    public FoodCategory create(String categoryName, String description) throws SQLException {
        String sql = "INSERT INTO food_categories (category_name, description) VALUES (?, ?)";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, categoryName);
            ps.setString(2, description);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return new FoodCategory(keys.getInt(1), categoryName, description);
                }
            }
            throw new SQLException("Creating category failed, no ID obtained.");
        }
    }

    public boolean update(int categoryId, String categoryName, String description) throws SQLException {
        String sql = "UPDATE food_categories SET category_name = ?, description = ? WHERE category_id = ?";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, categoryName);
            ps.setString(2, description);
            ps.setInt(3, categoryId);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean hasFoodItems(int categoryId) throws SQLException {
        String sql = "SELECT 1 FROM food_items WHERE category_id = ? LIMIT 1";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, categoryId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public boolean delete(int categoryId) throws SQLException {
        String sql = "DELETE FROM food_categories WHERE category_id = ?";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, categoryId);
            return ps.executeUpdate() > 0;
        }
    }

    private FoodCategory mapRow(ResultSet rs) throws SQLException {
        return new FoodCategory(
                rs.getInt("category_id"),
                rs.getString("category_name"),
                rs.getString("description")
        );
    }
}
