package com.canteenease.model;

/**
 * Represents a food category such as Breakfast, Lunch, Snacks, Beverages, or Fast Food.
 * Matches the `food_categories` table in MySQL.
 */
public class FoodCategory {

    private int categoryId;
    private String categoryName;
    private String description;

    public FoodCategory() {
    }

    public FoodCategory(int categoryId, String categoryName, String description) {
        this.categoryId = categoryId;
        this.categoryName = categoryName;
        this.description = description;
    }

    public int getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(int categoryId) {
        this.categoryId = categoryId;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public void setCategoryName(String categoryName) {
        this.categoryName = categoryName;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
