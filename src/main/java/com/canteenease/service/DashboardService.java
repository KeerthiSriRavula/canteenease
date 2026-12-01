package com.canteenease.service;

import com.canteenease.dao.OrderDAO;
import com.canteenease.util.AppException;
import jakarta.servlet.http.HttpServletResponse;

import java.sql.SQLException;
import java.util.Map;

/**
 * Provides daily order summaries and completed sales analytics for the staff dashboard.
 */
public class DashboardService {

    private final OrderDAO orderDAO;

    public DashboardService() {
        this(new OrderDAO());
    }

    public DashboardService(OrderDAO orderDAO) {
        this.orderDAO = orderDAO;
    }

    public Map<String, Object> getDailyDashboardSummary() {
        try {
            return orderDAO.getDailyDashboardSummary();
        } catch (SQLException e) {
            throw new AppException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to compute dashboard summary: " + e.getMessage());
        }
    }
}
