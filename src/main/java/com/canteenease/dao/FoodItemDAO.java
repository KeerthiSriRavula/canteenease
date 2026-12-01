package com.canteenease.dao;

import com.canteenease.model.FoodItem;
import com.canteenease.util.DBUtil;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Data Access Object for the `food_items` table.
 */
public class FoodItemDAO {

    private static final String BASE_SELECT =
            "SELECT fi.item_id, fi.item_name, fi.description, fi.category_id, fc.category_name, " +
            "fi.price, fi.image_path, fi.availability_status, fi.is_popular, fi.created_at, fi.updated_at " +
            "FROM food_items fi " +
            "INNER JOIN food_categories fc ON fi.category_id = fc.category_id ";

    public List<FoodItem> findAvailableMenu(Integer categoryId, String searchTerm) throws SQLException {
        return findFiltered(true, categoryId, searchTerm);
    }

    public List<FoodItem> findAllForStaff(Integer categoryId, String searchTerm) throws SQLException {
        return findFiltered(false, categoryId, searchTerm);
    }

    public List<FoodItem> findPopularAvailable(int limit) throws SQLException {
        String sql = BASE_SELECT +
                "WHERE fi.availability_status = 'AVAILABLE' " +
                "ORDER BY fi.is_popular DESC, fi.item_id ASC LIMIT ?";
        List<FoodItem> items = new ArrayList<>();
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    items.add(mapRow(rs));
                }
            }
        }
        return items;
    }

    public Optional<FoodItem> findById(int itemId) throws SQLException {
        String sql = BASE_SELECT + "WHERE fi.item_id = ?";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, itemId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        }
        return Optional.empty();
    }

    public FoodItem create(FoodItem item) throws SQLException {
        String sql = "INSERT INTO food_items " +
                "(item_name, description, category_id, price, image_path, availability_status, is_popular) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, item.getItemName());
            ps.setString(2, item.getDescription());
            ps.setInt(3, item.getCategoryId());
            ps.setBigDecimal(4, item.getPrice());
            ps.setString(5, item.getImagePath());
            ps.setString(6, item.getAvailabilityStatus());
            ps.setBoolean(7, item.isPopular());
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    int generatedId = keys.getInt(1);
                    return findById(generatedId).orElseThrow(
                            () -> new SQLException("Failed to load created food item."));
                }
            }
            throw new SQLException("Creating food item failed, no ID obtained.");
        }
    }

    public FoodItem update(FoodItem item) throws SQLException {
        String sql = "UPDATE food_items " +
                "SET item_name = ?, description = ?, category_id = ?, price = ?, " +
                "image_path = ?, availability_status = ?, is_popular = ? " +
                "WHERE item_id = ?";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, item.getItemName());
            ps.setString(2, item.getDescription());
            ps.setInt(3, item.getCategoryId());
            ps.setBigDecimal(4, item.getPrice());
            ps.setString(5, item.getImagePath());
            ps.setString(6, item.getAvailabilityStatus());
            ps.setBoolean(7, item.isPopular());
            ps.setInt(8, item.getItemId());
            ps.executeUpdate();
            return findById(item.getItemId()).orElseThrow(
                    () -> new SQLException("Food item not found after update."));
        }
    }

    public boolean updateAvailability(int itemId, String status) throws SQLException {
        String sql = "UPDATE food_items SET availability_status = ? WHERE item_id = ?";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status);
            ps.setInt(2, itemId);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean delete(int itemId) throws SQLException {
        String sql = "DELETE FROM food_items WHERE item_id = ?";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, itemId);
            return ps.executeUpdate() > 0;
        }
    }

    private List<FoodItem> findFiltered(boolean availableOnly, Integer categoryId, String searchTerm)
            throws SQLException {
        StringBuilder sql = new StringBuilder(BASE_SELECT);
        List<Object> params = new ArrayList<>();
        List<String> conditions = new ArrayList<>();

        if (availableOnly) {
            conditions.add("fi.availability_status = 'AVAILABLE'");
        }
        if (categoryId != null && categoryId > 0) {
            conditions.add("fi.category_id = ?");
            params.add(categoryId);
        }
        if (searchTerm != null && !searchTerm.trim().isEmpty()) {
            conditions.add("LOWER(fi.item_name) LIKE ?");
            params.add("%" + searchTerm.trim().toLowerCase() + "%");
        }

        if (!conditions.isEmpty()) {
            sql.append("WHERE ").append(String.join(" AND ", conditions)).append(" ");
        }
        sql.append("ORDER BY fc.category_id ASC, fi.item_name ASC");

        List<FoodItem> items = new ArrayList<>();
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                Object param = params.get(i);
                if (param instanceof Integer) {
                    ps.setInt(i + 1, (Integer) param);
                } else {
                    ps.setString(i + 1, (String) param);
                }
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    items.add(mapRow(rs));
                }
            }
        }
        return items;
    }

    private FoodItem mapRow(ResultSet rs) throws SQLException {
        FoodItem item = new FoodItem();
        item.setItemId(rs.getInt("item_id"));
        item.setItemName(rs.getString("item_name"));
        item.setDescription(rs.getString("description"));
        item.setCategoryId(rs.getInt("category_id"));
        item.setCategoryName(rs.getString("category_name"));
        item.setPrice(rs.getBigDecimal("price"));
        item.setImagePath(rs.getString("image_path"));
        item.setAvailabilityStatus(rs.getString("availability_status"));
        item.setPopular(rs.getBoolean("is_popular"));
        item.setCreatedAt(rs.getTimestamp("created_at"));
        item.setUpdatedAt(rs.getTimestamp("updated_at"));
        return item;
    }
}
