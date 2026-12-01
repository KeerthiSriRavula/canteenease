package com.canteenease.servlet;

import com.canteenease.service.DashboardService;
import com.canteenease.util.AppException;
import com.canteenease.util.JsonUtil;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.Map;

/**
 * Staff dashboard summary endpoint:
 * - GET /api/staff/dashboard
 */
@WebServlet(urlPatterns = "/api/staff/dashboard")
public class StaffDashboardServlet extends HttpServlet {

    private final DashboardService dashboardService = new DashboardService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            Map<String, Object> summary = dashboardService.getDailyDashboardSummary();
            JsonUtil.sendSuccess(response, HttpServletResponse.SC_OK, null, summary);
        } catch (AppException e) {
            JsonUtil.sendError(response, e.getStatusCode(), e.getMessage());
        }
    }
}
