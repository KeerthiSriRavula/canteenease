package com.canteenease.servlet;

import com.canteenease.filter.AuthFilter;
import com.canteenease.model.Order;
import com.canteenease.service.OrderService;
import com.canteenease.util.AppException;
import com.canteenease.util.JsonUtil;
import com.canteenease.util.ValidationUtil;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.util.List;

/**
 * Student-facing order endpoints (protected for STUDENT role by AuthFilter):
 * - POST /api/orders
 * - GET  /api/orders/my-orders
 * - GET  /api/orders/{id}
 * - PUT  /api/orders/{id}/cancel
 */
@WebServlet(urlPatterns = {"/api/orders", "/api/orders/*"})
public class OrderServlet extends HttpServlet {

    private final OrderService orderService = new OrderService();

    private static class PlaceOrderRequest {
        List<OrderService.CartLine> items;
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            String pathInfo = request.getPathInfo();
            if (pathInfo != null && !"/".equals(pathInfo)) {
                JsonUtil.sendError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
                return;
            }
            int studentId = getAuthenticatedUserId(request);
            PlaceOrderRequest body = JsonUtil.parseRequest(request, PlaceOrderRequest.class);
            Order placedOrder = orderService.placeOrder(studentId, body.items);
            JsonUtil.sendSuccess(response, HttpServletResponse.SC_CREATED,
                    "Order placed successfully.", placedOrder);
        } catch (AppException e) {
            JsonUtil.sendError(response, e.getStatusCode(), e.getMessage());
        } catch (Exception e) {
            JsonUtil.sendError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to place order.");
        }
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            int studentId = getAuthenticatedUserId(request);
            String pathInfo = request.getPathInfo();

            if ("/my-orders".equals(pathInfo)) {
                List<Order> orders = orderService.getStudentOrders(studentId);
                JsonUtil.sendSuccess(response, HttpServletResponse.SC_OK, null, orders);
                return;
            }

            if (pathInfo != null && pathInfo.length() > 1) {
                int orderId = ValidationUtil.parsePositiveIntOrThrow(pathInfo.substring(1), "order ID");
                Order order = orderService.getStudentOrderDetails(studentId, orderId);
                JsonUtil.sendSuccess(response, HttpServletResponse.SC_OK, null, order);
                return;
            }

            JsonUtil.sendError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
        } catch (AppException e) {
            JsonUtil.sendError(response, e.getStatusCode(), e.getMessage());
        }
    }

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            int studentId = getAuthenticatedUserId(request);
            String pathInfo = request.getPathInfo();
            if (pathInfo == null || !pathInfo.endsWith("/cancel")) {
                JsonUtil.sendError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
                return;
            }

            String idPart = pathInfo.substring(1, pathInfo.length() - "/cancel".length());
            int orderId = ValidationUtil.parsePositiveIntOrThrow(idPart, "order ID");
            Order cancelled = orderService.cancelStudentOrder(studentId, orderId);
            JsonUtil.sendSuccess(response, HttpServletResponse.SC_OK,
                    "Order cancelled successfully.", cancelled);
        } catch (AppException e) {
            JsonUtil.sendError(response, e.getStatusCode(), e.getMessage());
        }
    }

    private int getAuthenticatedUserId(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Integer userId = session != null ? (Integer) session.getAttribute(AuthFilter.SESSION_USER_ID) : null;
        if (userId == null) {
            throw new AppException(HttpServletResponse.SC_UNAUTHORIZED, "Please log in to continue.");
        }
        return userId;
    }
}
