package com.canteenease.servlet;

import com.canteenease.model.FoodItem;
import com.canteenease.service.FoodItemService;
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
 * Public student-facing menu endpoints:
 * - GET /api/menu            (supports ?categoryId=...&search=...&popular=true)
 * - GET /api/menu/{id}
 */
@WebServlet(urlPatterns = {"/api/menu", "/api/menu/*"})
public class MenuServlet extends HttpServlet {

    private final FoodItemService foodItemService = new FoodItemService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            String pathInfo = request.getPathInfo();
            if (pathInfo != null && !"/".equals(pathInfo)) {
                int itemId = ValidationUtil.parsePositiveIntOrThrow(pathInfo.substring(1), "item ID");
                FoodItem item = foodItemService.getFoodItemById(itemId);
                JsonUtil.sendSuccess(response, HttpServletResponse.SC_OK, null, item);
                return;
            }

            if ("true".equalsIgnoreCase(request.getParameter("popular"))) {
                List<FoodItem> popular = foodItemService.getPopularItems(6);
                JsonUtil.sendSuccess(response, HttpServletResponse.SC_OK, null, popular);
                return;
            }

            Integer categoryId = null;
            String rawCategory = request.getParameter("categoryId");
            if (rawCategory != null && !rawCategory.trim().isEmpty()) {
                categoryId = ValidationUtil.parsePositiveIntOrThrow(rawCategory.trim(), "categoryId");
            }
            String search = request.getParameter("search");

            List<FoodItem> items = foodItemService.getAvailableMenu(categoryId, search);
            JsonUtil.sendSuccess(response, HttpServletResponse.SC_OK, null, items);
        } catch (AppException e) {
            JsonUtil.sendError(response, e.getStatusCode(), e.getMessage());
        }
    }
}
