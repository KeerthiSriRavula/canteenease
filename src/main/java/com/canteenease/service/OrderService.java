package com.canteenease.service;

import com.canteenease.dao.FoodItemDAO;
import com.canteenease.dao.OrderDAO;
import com.canteenease.model.FoodItem;
import com.canteenease.model.Order;
import com.canteenease.model.OrderItem;
import com.canteenease.util.AppException;
import jakarta.servlet.http.HttpServletResponse;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.util.*;

/**
 * Enforces all order placement, cancellation, ownership, and status transition business rules.
 */
public class OrderService {

    public static final String STATUS_RECEIVED = "RECEIVED";
    public static final String STATUS_PREPARING = "PREPARING";
    public static final String STATUS_READY = "READY";
    public static final String STATUS_COLLECTED = "COLLECTED";
    public static final String STATUS_CANCELLED = "CANCELLED";

    public static class CartLine {
        private int itemId;
        private int quantity;

        public CartLine() {
        }

        public CartLine(int itemId, int quantity) {
            this.itemId = itemId;
            this.quantity = quantity;
        }

        public int getItemId() {
            return itemId;
        }

        public void setItemId(int itemId) {
            this.itemId = itemId;
        }

        public int getQuantity() {
            return quantity;
        }

        public void setQuantity(int quantity) {
            this.quantity = quantity;
        }
    }

    private final OrderDAO orderDAO;
    private final FoodItemDAO foodItemDAO;

    public OrderService() {
        this(new OrderDAO(), new FoodItemDAO());
    }

    public OrderService(OrderDAO orderDAO, FoodItemDAO foodItemDAO) {
        this.orderDAO = orderDAO;
        this.foodItemDAO = foodItemDAO;
    }

    /**
     * Validates cart items, retrieves authoritative prices from MySQL, computes the order total,
     * and persists the order + items inside an atomic transaction.
     */
    public Order placeOrder(int studentId, List<CartLine> requestedLines) {
        if (studentId <= 0) {
            throw new AppException(HttpServletResponse.SC_UNAUTHORIZED, "Authenticated student required.");
        }
        if (requestedLines == null || requestedLines.isEmpty()) {
            throw new AppException(HttpServletResponse.SC_BAD_REQUEST,
                    "Your cart is empty. Add at least one food item before placing an order.");
        }

        // Merge duplicate item IDs and validate positive quantities
        Map<Integer, Integer> mergedQuantities = new LinkedHashMap<>();
        for (CartLine line : requestedLines) {
            if (line == null || line.getItemId() <= 0) {
                throw new AppException(HttpServletResponse.SC_BAD_REQUEST, "Invalid food item in cart.");
            }
            if (line.getQuantity() <= 0) {
                throw new AppException(HttpServletResponse.SC_BAD_REQUEST,
                        "Item quantity must be a positive integer.");
            }
            mergedQuantities.merge(line.getItemId(), line.getQuantity(), Integer::sum);
        }

        try {
            List<OrderItem> resolvedItems = new ArrayList<>();
            BigDecimal totalAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

            for (Map.Entry<Integer, Integer> entry : mergedQuantities.entrySet()) {
                int itemId = entry.getKey();
                int qty = entry.getValue();

                FoodItem foodItem = foodItemDAO.findById(itemId).orElseThrow(
                        () -> new AppException(HttpServletResponse.SC_BAD_REQUEST,
                                "Food item #" + itemId + " does not exist.")
                );

                if (!"AVAILABLE".equalsIgnoreCase(foodItem.getAvailabilityStatus())) {
                    throw new AppException(HttpServletResponse.SC_BAD_REQUEST,
                            "'" + foodItem.getItemName() + "' is currently unavailable.");
                }

                // Always use price from database, never trust frontend totals
                BigDecimal unitPrice = foodItem.getPrice().setScale(2, RoundingMode.HALF_UP);
                BigDecimal subtotal = unitPrice.multiply(BigDecimal.valueOf(qty)).setScale(2, RoundingMode.HALF_UP);
                totalAmount = totalAmount.add(subtotal);

                OrderItem oi = new OrderItem();
                oi.setItemId(foodItem.getItemId());
                oi.setItemName(foodItem.getItemName());
                oi.setQuantity(qty);
                oi.setUnitPrice(unitPrice);
                oi.setSubtotal(subtotal);
                resolvedItems.add(oi);
            }

            return orderDAO.saveOrderTransaction(studentId, resolvedItems, totalAmount);
        } catch (AppException e) {
            throw e;
        } catch (SQLException e) {
            throw new AppException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to place order: " + e.getMessage());
        }
    }

    public List<Order> getStudentOrders(int studentId) {
        try {
            return orderDAO.findByStudentId(studentId);
        } catch (SQLException e) {
            throw new AppException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to load your orders: " + e.getMessage());
        }
    }

    public Order getStudentOrderDetails(int studentId, int orderId) {
        try {
            Order order = orderDAO.findByIdWithItems(orderId)
                    .orElseThrow(() -> new AppException(HttpServletResponse.SC_NOT_FOUND, "Order not found."));
            if (order.getStudentId() != studentId) {
                throw new AppException(HttpServletResponse.SC_FORBIDDEN,
                        "Access denied. You can only view your own orders.");
            }
            return order;
        } catch (AppException e) {
            throw e;
        } catch (SQLException e) {
            throw new AppException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to load order details: " + e.getMessage());
        }
    }

    public Order cancelStudentOrder(int studentId, int orderId) {
        try {
            Order order = orderDAO.findById(orderId)
                    .orElseThrow(() -> new AppException(HttpServletResponse.SC_NOT_FOUND, "Order not found."));
            if (order.getStudentId() != studentId) {
                throw new AppException(HttpServletResponse.SC_FORBIDDEN,
                        "Access denied. You cannot modify another student's order.");
            }
            if (!STATUS_RECEIVED.equals(order.getOrderStatus())) {
                throw new AppException(HttpServletResponse.SC_BAD_REQUEST,
                        "Order cannot be cancelled once preparation has started (current status: "
                                + order.getOrderStatus() + ").");
            }
            orderDAO.updateStatus(orderId, STATUS_CANCELLED, null);
            return orderDAO.findByIdWithItems(orderId)
                    .orElseThrow(() -> new AppException(HttpServletResponse.SC_NOT_FOUND, "Order not found."));
        } catch (AppException e) {
            throw e;
        } catch (SQLException e) {
            throw new AppException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to cancel order: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------------
    // Staff Order Management
    // ------------------------------------------------------------------------

    public List<Order> getOrdersForStaff(String statusFilter, boolean activeQueueOnly) {
        try {
            return orderDAO.findForStaff(statusFilter, activeQueueOnly);
        } catch (SQLException e) {
            throw new AppException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to load orders: " + e.getMessage());
        }
    }

    public Order getOrderDetailsForStaff(int orderId) {
        try {
            return orderDAO.findByIdWithItems(orderId)
                    .orElseThrow(() -> new AppException(HttpServletResponse.SC_NOT_FOUND, "Order not found."));
        } catch (SQLException e) {
            throw new AppException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to load order details: " + e.getMessage());
        }
    }

    public Order updateOrderStatusByStaff(int orderId, String nextStatusRaw) {
        if (nextStatusRaw == null || nextStatusRaw.trim().isEmpty()) {
            throw new AppException(HttpServletResponse.SC_BAD_REQUEST, "Target order status is required.");
        }
        String nextStatus = nextStatusRaw.trim().toUpperCase();

        try {
            Order order = orderDAO.findById(orderId)
                    .orElseThrow(() -> new AppException(HttpServletResponse.SC_NOT_FOUND, "Order not found."));

            String currentStatus = order.getOrderStatus();
            if (!isValidStaffTransition(currentStatus, nextStatus)) {
                throw new AppException(HttpServletResponse.SC_BAD_REQUEST,
                        "Invalid status transition from " + currentStatus + " to " + nextStatus + ".");
            }

            // When marked COLLECTED (Pay at Counter), mark payment_status as PAID
            String nextPaymentStatus = STATUS_COLLECTED.equals(nextStatus) ? "PAID" : null;
            orderDAO.updateStatus(orderId, nextStatus, nextPaymentStatus);

            return orderDAO.findByIdWithItems(orderId)
                    .orElseThrow(() -> new AppException(HttpServletResponse.SC_NOT_FOUND, "Order not found."));
        } catch (AppException e) {
            throw e;
        } catch (SQLException e) {
            throw new AppException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to update order status: " + e.getMessage());
        }
    }

    /**
     * Valid linear staff progression:
     * RECEIVED -> PREPARING -> READY -> COLLECTED
     */
    public boolean isValidStaffTransition(String currentStatus, String nextStatus) {
        if (STATUS_RECEIVED.equals(currentStatus)) {
            return STATUS_PREPARING.equals(nextStatus);
        }
        if (STATUS_PREPARING.equals(currentStatus)) {
            return STATUS_READY.equals(nextStatus);
        }
        if (STATUS_READY.equals(currentStatus)) {
            return STATUS_COLLECTED.equals(nextStatus);
        }
        return false;
    }
}
