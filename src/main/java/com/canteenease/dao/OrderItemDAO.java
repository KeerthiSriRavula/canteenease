package com.canteenease.dao;

import com.canteenease.model.OrderItem;
import com.canteenease.util.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Data Access Object for the `order_items` table.
 */
public class OrderItemDAO {

    /**
     * Inserts all line items for an order within an existing JDBC transaction.
     */
    public void insertBatch(Connection conn, int orderId, List<OrderItem> items) throws SQLException {
        String sql = "INSERT INTO order_items (order_id, item_id, item_name, quantity, unit_price, subtotal) " +
                "VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (OrderItem item : items) {
                ps.setInt(1, orderId);
                if (item.getItemId() != null) {
                    ps.setInt(2, item.getItemId());
                } else {
                    ps.setNull(2, java.sql.Types.INTEGER);
                }
                ps.setString(3, item.getItemName());
                ps.setInt(4, item.getQuantity());
                ps.setBigDecimal(5, item.getUnitPrice());
                ps.setBigDecimal(6, item.getSubtotal());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    public List<OrderItem> findByOrderId(int orderId) throws SQLException {
        try (Connection conn = DBUtil.getConnection()) {
            return findByOrderId(conn, orderId);
        }
    }

    public List<OrderItem> findByOrderId(Connection conn, int orderId) throws SQLException {
        String sql = "SELECT order_item_id, order_id, item_id, item_name, quantity, unit_price, subtotal " +
                "FROM order_items WHERE order_id = ? ORDER BY order_item_id ASC";
        List<OrderItem> items = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    OrderItem oi = new OrderItem();
                    oi.setOrderItemId(rs.getInt("order_item_id"));
                    oi.setOrderId(rs.getInt("order_id"));
                    int rawItemId = rs.getInt("item_id");
                    oi.setItemId(rs.wasNull() ? null : rawItemId);
                    oi.setItemName(rs.getString("item_name"));
                    oi.setQuantity(rs.getInt("quantity"));
                    oi.setUnitPrice(rs.getBigDecimal("unit_price"));
                    oi.setSubtotal(rs.getBigDecimal("subtotal"));
                    items.add(oi);
                }
            }
        }
        return items;
    }
}
