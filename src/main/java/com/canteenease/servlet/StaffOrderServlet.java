package com.canteenease.servlet;

import com.canteenease.model.Order;
import com.canteenease.service.OrderService;
import com.canteenease.util.AppException;
import com.canteenease.util.JsonUtil;
import com.canteenease.util.ValidationUtil;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;

/**
 * Staff-only order processing endpoints (protected by AuthFilter):
 * - GET /api/staff/orders
 * - GET /api/staff/orders/{id}
 * - PUT /api/staff/orders/{id}/status
 */
@WebServlet(urlPatterns = {"/api/staff/orders", "/api/staff/orders/*"})
public class StaffOrderServlet extends HttpServlet {

    private final OrderService orderService = new OrderService();

    private static class UpdateStatusRequest {
        String orderStatus;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            String pathInfo = request.getPathInfo();
            if (pathInfo != null && !"/".equals(pathInfo)) {
                int orderId = ValidationUtil.parsePositiveIntOrThrow(pathInfo.substring(1), "order ID");
                Order order = orderService.getOrderDetailsForStaff(orderId);
                JsonUtil.sendSuccess(response, HttpServletResponse.SC_OK, null, order);
                return;
            }

            String statusFilter = request.getParameter("status");
            boolean activeQueueOnly = "active".equalsIgnoreCase(request.getParameter("queue"));
            List<Order> orders = orderService.getOrdersForStaff(statusFilter, activeQueueOnly);
            JsonUtil.sendSuccess(response, HttpServletResponse.SC_OK, null, orders);
        } catch (AppException e) {
            JsonUtil.sendError(response, e.getStatusCode(), e.getMessage());
        }
    }

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            String pathInfo = request.getPathInfo();
            if (pathInfo == null || !pathInfo.endsWith("/status")) {
                JsonUtil.sendError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
                return;
            }

            String idPart = pathInfo.substring(1, pathInfo.length() - "/status".length());
            int orderId = ValidationUtil.parsePositiveIntOrThrow(idPart, "order ID");
            UpdateStatusRequest body = JsonUtil.parseRequest(request, UpdateStatusRequest.class);

            Order updated = orderService.updateOrderStatusByStaff(orderId, body.orderStatus);
            JsonUtil.sendSuccess(response, HttpServletResponse.SC_OK,
                    "Order status updated to " + updated.getOrderStatus() + ".", updated);
        } catch (AppException e) {
            JsonUtil.sendError(response, e.getStatusCode(), e.getMessage());
        }
    }
}
