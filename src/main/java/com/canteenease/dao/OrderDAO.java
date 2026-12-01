package com.canteenease.dao;

import com.canteenease.model.Order;
import com.canteenease.model.OrderItem;
import com.canteenease.util.AppException;
import com.canteenease.util.DBUtil;

import java.math.BigDecimal;
import java.sql.*;
import java.util.*;

/**
 * Data Access Object for the `orders` table and dashboard aggregate queries.
 */
public class OrderDAO {

    private static final String BASE_ORDER_SELECT =
            "SELECT o.order_id, o.order_code, o.student_id, u.full_name AS student_name, " +
            "u.student_registration_number, o.order_date, o.total_amount, o.order_status, " +
            "o.payment_method, o.payment_status, o.updated_at, " +
            "COALESCE((SELECT SUM(oi.quantity) FROM order_items oi WHERE oi.order_id = o.order_id), 0) AS item_count " +
            "FROM orders o " +
            "INNER JOIN users u ON o.student_id = u.user_id ";

    private final OrderItemDAO orderItemDAO;

    public OrderDAO() {
        this(new OrderItemDAO());
    }

    public OrderDAO(OrderItemDAO orderItemDAO) {
        this.orderItemDAO = orderItemDAO;
    }

    /**
     * Saves an order, generates its unique ORD-000xxx token from the auto-increment order_id,
     * and inserts all order items atomically inside a single database transaction.
     */
    public Order saveOrderTransaction(int studentId, List<OrderItem> resolvedItems, BigDecimal totalAmount)
            throws SQLException {
        Connection conn = null;
        try {
            conn = DBUtil.getConnection();
            conn.setAutoCommit(false);

            // 1. Insert order header
            String insertOrderSql =
                    "INSERT INTO orders (student_id, total_amount, order_status, payment_method, payment_status) " +
                    "VALUES (?, ?, 'RECEIVED', 'PAY_AT_COUNTER', 'PENDING')";
            int orderId;
            try (PreparedStatement ps = conn.prepareStatement(insertOrderSql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setInt(1, studentId);
                ps.setBigDecimal(2, totalAmount);
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (!keys.next()) {
                        throw new SQLException("Order creation failed: no order_id returned.");
                    }
                    orderId = keys.getInt(1);
                }
            }

            // 2. Generate unique order token from DB order_id and update record
            String orderCode = formatOrderCode(orderId);
            String updateCodeSql = "UPDATE orders SET order_code = ? WHERE order_id = ?";
            try (PreparedStatement ps = conn.prepareStatement(updateCodeSql)) {
                ps.setString(1, orderCode);
                ps.setInt(2, orderId);
                ps.executeUpdate();
            }

            // 3. Verify availability again inside transaction and insert order items
            String checkAvailSql = "SELECT availability_status FROM food_items WHERE item_id = ?";
            try (PreparedStatement checkPs = conn.prepareStatement(checkAvailSql)) {
                for (OrderItem oi : resolvedItems) {
                    checkPs.setInt(1, oi.getItemId());
                    try (ResultSet rs = checkPs.executeQuery()) {
                        if (!rs.next() || !"AVAILABLE".equalsIgnoreCase(rs.getString("availability_status"))) {
                            throw new AppException(400,
                                    "Item '" + oi.getItemName() + "' is no longer available.");
                        }
                    }
                }
            }

            orderItemDAO.insertBatch(conn, orderId, resolvedItems);

            conn.commit();
            return findByIdWithItems(orderId).orElseThrow(
                    () -> new SQLException("Failed to load placed order."));
        } catch (SQLException | RuntimeException ex) {
            if (conn != null) {
                try {
                    conn.rollback();
                } catch (SQLException ignored) {
                }
            }
            throw ex;
        } finally {
            if (conn != null) {
                try {
                    conn.setAutoCommit(true);
                    conn.close();
                } catch (SQLException ignored) {
                }
            }
        }
    }

    public static String formatOrderCode(int orderId) {
        return String.format("ORD-%06d", orderId);
    }

    public Optional<Order> findById(int orderId) throws SQLException {
        String sql = BASE_ORDER_SELECT + "WHERE o.order_id = ?";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        }
        return Optional.empty();
    }

    public Optional<Order> findByIdWithItems(int orderId) throws SQLException {
        Optional<Order> opt = findById(orderId);
        if (opt.isPresent()) {
            Order order = opt.get();
            order.setItems(orderItemDAO.findByOrderId(orderId));
        }
        return opt;
    }

    public List<Order> findByStudentId(int studentId) throws SQLException {
        String sql = BASE_ORDER_SELECT + "WHERE o.student_id = ? ORDER BY o.order_date DESC, o.order_id DESC";
        List<Order> orders = new ArrayList<>();
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    orders.add(mapRow(rs));
                }
            }
        }
        return orders;
    }

    /**
     * Lists orders for staff view.
     * Active/pending orders are sorted oldest-first (FIFO queue); completed/all can filter by status.
     */
    public List<Order> findForStaff(String statusFilter, boolean activeQueueOnly) throws SQLException {
        StringBuilder sql = new StringBuilder(BASE_ORDER_SELECT);
        List<String> params = new ArrayList<>();

        if (activeQueueOnly) {
            sql.append("WHERE o.order_status IN ('RECEIVED', 'PREPARING', 'READY') ");
            sql.append("ORDER BY o.order_date ASC, o.order_id ASC");
        } else if (statusFilter != null && !statusFilter.trim().isEmpty()) {
            sql.append("WHERE o.order_status = ? ");
            params.add(statusFilter.trim().toUpperCase());
            if ("RECEIVED".equals(params.get(0)) || "PREPARING".equals(params.get(0)) || "READY".equals(params.get(0))) {
                sql.append("ORDER BY o.order_date ASC, o.order_id ASC");
            } else {
                sql.append("ORDER BY o.order_date DESC, o.order_id DESC");
            }
        } else {
            // Show active orders first (oldest first), then completed/cancelled newest first
            sql.append("ORDER BY CASE WHEN o.order_status IN ('RECEIVED','PREPARING','READY') THEN 0 ELSE 1 END ASC, ");
            sql.append("CASE WHEN o.order_status IN ('RECEIVED','PREPARING','READY') THEN o.order_date END ASC, ");
            sql.append("o.order_date DESC, o.order_id DESC");
        }

        List<Order> orders = new ArrayList<>();
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setString(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    orders.add(mapRow(rs));
                }
            }
        }
        return orders;
    }

    public boolean updateStatus(int orderId, String nextStatus, String paymentStatus) throws SQLException {
        String sql = paymentStatus != null
                ? "UPDATE orders SET order_status = ?, payment_status = ? WHERE order_id = ?"
                : "UPDATE orders SET order_status = ? WHERE order_id = ?";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, nextStatus);
            if (paymentStatus != null) {
                ps.setString(2, paymentStatus);
                ps.setInt(3, orderId);
            } else {
                ps.setInt(2, orderId);
            }
            return ps.executeUpdate() > 0;
        }
    }

    /**
     * Fetches daily summary metrics using basic SQL aggregate queries for today's date.
     */
    public Map<String, Object> getDailyDashboardSummary() throws SQLException {
        Map<String, Object> summary = new LinkedHashMap<>();

        String statsSql =
                "SELECT " +
                "COUNT(*) AS total_orders_today, " +
                "COALESCE(SUM(CASE WHEN order_status = 'RECEIVED' THEN 1 ELSE 0 END), 0) AS received_orders, " +
                "COALESCE(SUM(CASE WHEN order_status = 'PREPARING' THEN 1 ELSE 0 END), 0) AS preparing_orders, " +
                "COALESCE(SUM(CASE WHEN order_status = 'READY' THEN 1 ELSE 0 END), 0) AS ready_orders, " +
                "COALESCE(SUM(CASE WHEN order_status = 'COLLECTED' THEN 1 ELSE 0 END), 0) AS completed_orders, " +
                "COALESCE(SUM(CASE WHEN order_status = 'CANCELLED' THEN 1 ELSE 0 END), 0) AS cancelled_orders, " +
                "COALESCE(SUM(CASE WHEN order_status = 'COLLECTED' THEN total_amount ELSE 0 END), 0.00) AS total_sales_today " +
                "FROM orders WHERE CAST(order_date AS DATE) = CURRENT_DATE";

        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(statsSql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                summary.put("totalOrdersToday", rs.getInt("total_orders_today"));
                summary.put("newOrders", rs.getInt("received_orders"));
                summary.put("preparingOrders", rs.getInt("preparing_orders"));
                summary.put("readyOrders", rs.getInt("ready_orders"));
                summary.put("completedOrders", rs.getInt("completed_orders"));
                summary.put("cancelledOrders", rs.getInt("cancelled_orders"));
                summary.put("totalSalesToday", rs.getBigDecimal("total_sales_today"));
            }
        }

        // Most ordered food items today (excluding cancelled orders)
        String topItemsSql =
                "SELECT oi.item_name, SUM(oi.quantity) AS total_qty, SUM(oi.subtotal) AS total_revenue " +
                "FROM order_items oi " +
                "INNER JOIN orders o ON oi.order_id = o.order_id " +
                "WHERE CAST(o.order_date AS DATE) = CURRENT_DATE AND o.order_status <> 'CANCELLED' " +
                "GROUP BY oi.item_name " +
                "ORDER BY total_qty DESC " +
                "LIMIT 5";

        List<Map<String, Object>> popularToday = new ArrayList<>();
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(topItemsSql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("itemName", rs.getString("item_name"));
                row.put("totalQuantity", rs.getInt("total_qty"));
                row.put("totalRevenue", rs.getBigDecimal("total_revenue"));
                popularToday.add(row);
            }
        }
        summary.put("popularItemsToday", popularToday);
        return summary;
    }

    private Order mapRow(ResultSet rs) throws SQLException {
        Order order = new Order();
        order.setOrderId(rs.getInt("order_id"));
        order.setOrderCode(rs.getString("order_code"));
        order.setStudentId(rs.getInt("student_id"));
        order.setStudentName(rs.getString("student_name"));
        order.setStudentRegistrationNumber(rs.getString("student_registration_number"));
        order.setOrderDate(rs.getTimestamp("order_date"));
        order.setTotalAmount(rs.getBigDecimal("total_amount"));
        order.setOrderStatus(rs.getString("order_status"));
        order.setPaymentMethod(rs.getString("payment_method"));
        order.setPaymentStatus(rs.getString("payment_status"));
        order.setUpdatedAt(rs.getTimestamp("updated_at"));
        order.setItemCount(rs.getInt("item_count"));
        return order;
    }
}
