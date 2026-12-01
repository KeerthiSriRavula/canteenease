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
import java.math.BigDecimal;
import java.util.List;

/**
 * Staff-only menu management endpoints (protected by AuthFilter):
 * - GET    /api/staff/menu
 * - POST   /api/staff/menu
 * - PUT    /api/staff/menu/{id}
 * - DELETE /api/staff/menu/{id}
 */
@WebServlet(urlPatterns = {"/api/staff/menu", "/api/staff/menu/*"})
public class StaffMenuServlet extends HttpServlet {

    private final FoodItemService foodItemService = new FoodItemService();

    private static class FoodItemRequest {
        String itemName;
        String description;
        Integer categoryId;
        BigDecimal price;
        String imagePath;
        String availabilityStatus;
        Boolean popular;
        Boolean availabilityOnly;
    }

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

            Integer categoryId = null;
            String rawCategory = request.getParameter("categoryId");
            if (rawCategory != null && !rawCategory.trim().isEmpty()) {
                categoryId = ValidationUtil.parsePositiveIntOrThrow(rawCategory.trim(), "categoryId");
            }
            String search = request.getParameter("search");

            List<FoodItem> items = foodItemService.getAllMenuForStaff(categoryId, search);
            JsonUtil.sendSuccess(response, HttpServletResponse.SC_OK, null, items);
        } catch (AppException e) {
            JsonUtil.sendError(response, e.getStatusCode(), e.getMessage());
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            FoodItemRequest body = JsonUtil.parseRequest(request, FoodItemRequest.class);
            int categoryId = body.categoryId != null ? body.categoryId : 0;
            boolean popular = Boolean.TRUE.equals(body.popular);

            FoodItem created = foodItemService.createFoodItem(
                    body.itemName,
                    body.description,
                    categoryId,
                    body.price,
                    body.imagePath,
                    body.availabilityStatus,
                    popular
            );
            JsonUtil.sendSuccess(response, HttpServletResponse.SC_CREATED,
                    "Food item added successfully.", created);
        } catch (AppException e) {
            JsonUtil.sendError(response, e.getStatusCode(), e.getMessage());
        }
    }

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            int itemId = extractId(request);
            FoodItemRequest body = JsonUtil.parseRequest(request, FoodItemRequest.class);

            if (Boolean.TRUE.equals(body.availabilityOnly)) {
                FoodItem updated = foodItemService.updateAvailability(itemId, body.availabilityStatus);
                JsonUtil.sendSuccess(response, HttpServletResponse.SC_OK,
                        "Availability updated successfully.", updated);
                return;
            }

            int categoryId = body.categoryId != null ? body.categoryId : 0;
            boolean popular = Boolean.TRUE.equals(body.popular);
            FoodItem updated = foodItemService.updateFoodItem(
                    itemId,
                    body.itemName,
                    body.description,
                    categoryId,
                    body.price,
                    body.imagePath,
                    body.availabilityStatus,
                    popular
            );
            JsonUtil.sendSuccess(response, HttpServletResponse.SC_OK,
                    "Food item updated successfully.", updated);
        } catch (AppException e) {
            JsonUtil.sendError(response, e.getStatusCode(), e.getMessage());
        }
    }

    @Override
    protected void doDelete(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            int itemId = extractId(request);
            foodItemService.deleteFoodItem(itemId);
            JsonUtil.sendSuccess(response, HttpServletResponse.SC_OK,
                    "Food item deleted successfully.", null);
        } catch (AppException e) {
            JsonUtil.sendError(response, e.getStatusCode(), e.getMessage());
        }
    }

    private int extractId(HttpServletRequest request) {
        String pathInfo = request.getPathInfo();
        if (pathInfo == null || pathInfo.length() <= 1) {
            throw new AppException(HttpServletResponse.SC_BAD_REQUEST, "Food item ID is required.");
        }
        return ValidationUtil.parsePositiveIntOrThrow(pathInfo.substring(1), "item ID");
    }
}
