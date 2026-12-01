package com.canteenease.servlet;

import com.canteenease.model.FoodCategory;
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
 * Handles food category endpoints:
 * - GET    /api/categories               (public)
 * - GET    /api/staff/categories         (staff)
 * - POST   /api/staff/categories         (staff)
 * - PUT    /api/staff/categories/{id}    (staff)
 * - DELETE /api/staff/categories/{id}    (staff)
 */
@WebServlet(urlPatterns = {"/api/categories", "/api/staff/categories", "/api/staff/categories/*"})
public class CategoryServlet extends HttpServlet {

    private final FoodItemService foodItemService = new FoodItemService();

    private static class CategoryRequest {
        String categoryName;
        String description;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            List<FoodCategory> categories = foodItemService.getAllCategories();
            JsonUtil.sendSuccess(response, HttpServletResponse.SC_OK, null, categories);
        } catch (AppException e) {
            JsonUtil.sendError(response, e.getStatusCode(), e.getMessage());
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            CategoryRequest body = JsonUtil.parseRequest(request, CategoryRequest.class);
            FoodCategory created = foodItemService.createCategory(body.categoryName, body.description);
            JsonUtil.sendSuccess(response, HttpServletResponse.SC_CREATED,
                    "Category created successfully.", created);
        } catch (AppException e) {
            JsonUtil.sendError(response, e.getStatusCode(), e.getMessage());
        }
    }

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            int categoryId = extractId(request);
            CategoryRequest body = JsonUtil.parseRequest(request, CategoryRequest.class);
            FoodCategory updated = foodItemService.updateCategory(categoryId, body.categoryName, body.description);
            JsonUtil.sendSuccess(response, HttpServletResponse.SC_OK,
                    "Category updated successfully.", updated);
        } catch (AppException e) {
            JsonUtil.sendError(response, e.getStatusCode(), e.getMessage());
        }
    }

    @Override
    protected void doDelete(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            int categoryId = extractId(request);
            foodItemService.deleteCategory(categoryId);
            JsonUtil.sendSuccess(response, HttpServletResponse.SC_OK,
                    "Category deleted successfully.", null);
        } catch (AppException e) {
            JsonUtil.sendError(response, e.getStatusCode(), e.getMessage());
        }
    }

    private int extractId(HttpServletRequest request) {
        String pathInfo = request.getPathInfo();
        if (pathInfo == null || pathInfo.length() <= 1) {
            throw new AppException(HttpServletResponse.SC_BAD_REQUEST, "Category ID is required.");
        }
        return ValidationUtil.parsePositiveIntOrThrow(pathInfo.substring(1), "category ID");
    }
}
