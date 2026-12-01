package com.canteenease.service;

import com.canteenease.dao.FoodCategoryDAO;
import com.canteenease.dao.FoodItemDAO;
import com.canteenease.model.FoodCategory;
import com.canteenease.model.FoodItem;
import com.canteenease.util.AppException;
import com.canteenease.util.ValidationUtil;
import jakarta.servlet.http.HttpServletResponse;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.util.List;

/**
 * Business logic for food categories and menu item management.
 */
public class FoodItemService {

    private static final String DEFAULT_IMAGE_PATH = "assets/images/default-food.svg";

    private final FoodCategoryDAO categoryDAO;
    private final FoodItemDAO foodItemDAO;

    public FoodItemService() {
        this(new FoodCategoryDAO(), new FoodItemDAO());
    }

    public FoodItemService(FoodCategoryDAO categoryDAO, FoodItemDAO foodItemDAO) {
        this.categoryDAO = categoryDAO;
        this.foodItemDAO = foodItemDAO;
    }

    // ------------------------------------------------------------------------
    // Category Operations
    // ------------------------------------------------------------------------

    public List<FoodCategory> getAllCategories() {
        try {
            return categoryDAO.findAll();
        } catch (SQLException e) {
            throw new AppException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to load categories: " + e.getMessage());
        }
    }

    public FoodCategory createCategory(String name, String description) {
        if (ValidationUtil.isBlank(name)) {
            throw new AppException(HttpServletResponse.SC_BAD_REQUEST, "Category name is required.");
        }
        try {
            return categoryDAO.create(name.trim(), ValidationUtil.trimOrNull(description));
        } catch (SQLException e) {
            if (e.getMessage() != null && e.getMessage().toLowerCase().contains("duplicate")) {
                throw new AppException(HttpServletResponse.SC_CONFLICT, "Category already exists.");
            }
            throw new AppException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to create category: " + e.getMessage());
        }
    }

    public FoodCategory updateCategory(int categoryId, String name, String description) {
        if (ValidationUtil.isBlank(name)) {
            throw new AppException(HttpServletResponse.SC_BAD_REQUEST, "Category name is required.");
        }
        try {
            boolean updated = categoryDAO.update(categoryId, name.trim(), ValidationUtil.trimOrNull(description));
            if (!updated) {
                throw new AppException(HttpServletResponse.SC_NOT_FOUND, "Category not found.");
            }
            return categoryDAO.findById(categoryId)
                    .orElseThrow(() -> new AppException(HttpServletResponse.SC_NOT_FOUND, "Category not found."));
        } catch (SQLException e) {
            throw new AppException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to update category: " + e.getMessage());
        }
    }

    public void deleteCategory(int categoryId) {
        try {
            if (categoryDAO.hasFoodItems(categoryId)) {
                throw new AppException(HttpServletResponse.SC_CONFLICT,
                        "Cannot delete category because menu items are assigned to it.");
            }
            boolean deleted = categoryDAO.delete(categoryId);
            if (!deleted) {
                throw new AppException(HttpServletResponse.SC_NOT_FOUND, "Category not found.");
            }
        } catch (SQLException e) {
            throw new AppException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to delete category: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------------
    // Menu Operations
    // ------------------------------------------------------------------------

    public List<FoodItem> getAvailableMenu(Integer categoryId, String searchTerm) {
        try {
            return foodItemDAO.findAvailableMenu(categoryId, searchTerm);
        } catch (SQLException e) {
            throw new AppException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to load menu: " + e.getMessage());
        }
    }

    public List<FoodItem> getPopularItems(int limit) {
        try {
            return foodItemDAO.findPopularAvailable(limit > 0 ? limit : 6);
        } catch (SQLException e) {
            throw new AppException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to load popular items: " + e.getMessage());
        }
    }

    public List<FoodItem> getAllMenuForStaff(Integer categoryId, String searchTerm) {
        try {
            return foodItemDAO.findAllForStaff(categoryId, searchTerm);
        } catch (SQLException e) {
            throw new AppException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to load staff menu: " + e.getMessage());
        }
    }

    public FoodItem getFoodItemById(int itemId) {
        try {
            return foodItemDAO.findById(itemId)
                    .orElseThrow(() -> new AppException(HttpServletResponse.SC_NOT_FOUND, "Food item not found."));
        } catch (SQLException e) {
            throw new AppException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to load food item: " + e.getMessage());
        }
    }

    public FoodItem createFoodItem(String name, String description, int categoryId,
                                   BigDecimal price, String imagePath,
                                   String availabilityStatus, boolean popular) {
        FoodItem item = validateAndBuildItem(0, name, description, categoryId, price,
                imagePath, availabilityStatus, popular);
        try {
            ensureCategoryExists(categoryId);
            return foodItemDAO.create(item);
        } catch (SQLException e) {
            throw new AppException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to create food item: " + e.getMessage());
        }
    }

    public FoodItem updateFoodItem(int itemId, String name, String description, int categoryId,
                                   BigDecimal price, String imagePath,
                                   String availabilityStatus, boolean popular) {
        FoodItem item = validateAndBuildItem(itemId, name, description, categoryId, price,
                imagePath, availabilityStatus, popular);
        try {
            if (foodItemDAO.findById(itemId).isEmpty()) {
                throw new AppException(HttpServletResponse.SC_NOT_FOUND, "Food item not found.");
            }
            ensureCategoryExists(categoryId);
            return foodItemDAO.update(item);
        } catch (SQLException e) {
            throw new AppException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to update food item: " + e.getMessage());
        }
    }

    public FoodItem updateAvailability(int itemId, String availabilityStatus) {
        String normalized = normalizeAvailability(availabilityStatus);
        try {
            boolean updated = foodItemDAO.updateAvailability(itemId, normalized);
            if (!updated) {
                throw new AppException(HttpServletResponse.SC_NOT_FOUND, "Food item not found.");
            }
            return getFoodItemById(itemId);
        } catch (SQLException e) {
            throw new AppException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to update availability: " + e.getMessage());
        }
    }

    public void deleteFoodItem(int itemId) {
        try {
            boolean deleted = foodItemDAO.delete(itemId);
            if (!deleted) {
                throw new AppException(HttpServletResponse.SC_NOT_FOUND, "Food item not found.");
            }
        } catch (SQLException e) {
            throw new AppException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to delete food item: " + e.getMessage());
        }
    }

    private void ensureCategoryExists(int categoryId) throws SQLException {
        if (categoryDAO.findById(categoryId).isEmpty()) {
            throw new AppException(HttpServletResponse.SC_BAD_REQUEST, "Selected food category does not exist.");
        }
    }

    private FoodItem validateAndBuildItem(int itemId, String name, String description, int categoryId,
                                          BigDecimal price, String imagePath,
                                          String availabilityStatus, boolean popular) {
        if (ValidationUtil.isBlank(name)) {
            throw new AppException(HttpServletResponse.SC_BAD_REQUEST, "Food item name is required.");
        }
        if (categoryId <= 0) {
            throw new AppException(HttpServletResponse.SC_BAD_REQUEST, "A valid food category is required.");
        }
        if (!ValidationUtil.isPositiveDecimal(price)) {
            throw new AppException(HttpServletResponse.SC_BAD_REQUEST, "Price must be greater than zero.");
        }

        FoodItem item = new FoodItem();
        item.setItemId(itemId);
        item.setItemName(name.trim());
        item.setDescription(ValidationUtil.trimOrNull(description));
        item.setCategoryId(categoryId);
        item.setPrice(price.setScale(2, RoundingMode.HALF_UP));
        item.setImagePath(ValidationUtil.isBlank(imagePath) ? DEFAULT_IMAGE_PATH : imagePath.trim());
        item.setAvailabilityStatus(
                ValidationUtil.isBlank(availabilityStatus)
                        ? "AVAILABLE"
                        : normalizeAvailability(availabilityStatus)
        );
        item.setPopular(popular);
        return item;
    }

    private String normalizeAvailability(String raw) {
        if (raw == null) {
            throw new AppException(HttpServletResponse.SC_BAD_REQUEST,
                    "Availability status must be AVAILABLE or UNAVAILABLE.");
        }
        String upper = raw.trim().toUpperCase();
        if (!"AVAILABLE".equals(upper) && !"UNAVAILABLE".equals(upper)) {
            throw new AppException(HttpServletResponse.SC_BAD_REQUEST,
                    "Availability status must be AVAILABLE or UNAVAILABLE.");
        }
        return upper;
    }
}
