package com.canteenease.service;

import com.canteenease.dao.FoodCategoryDAO;
import com.canteenease.dao.FoodItemDAO;
import com.canteenease.model.FoodCategory;
import com.canteenease.model.FoodItem;
import com.canteenease.util.AppException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class FoodItemServiceTest {

    private static class InMemoryCategoryDAO extends FoodCategoryDAO {
        private final Map<Integer, FoodCategory> store = new LinkedHashMap<>();
        private int seq = 1;
        private boolean simulateHasItems = false;

        void seed(String name) {
            int id = seq++;
            store.put(id, new FoodCategory(id, name, ""));
        }

        @Override
        public List<FoodCategory> findAll() {
            return new ArrayList<>(store.values());
        }

        @Override
        public Optional<FoodCategory> findById(int categoryId) {
            return Optional.ofNullable(store.get(categoryId));
        }

        @Override
        public FoodCategory create(String name, String description) {
            int id = seq++;
            FoodCategory fc = new FoodCategory(id, name, description);
            store.put(id, fc);
            return fc;
        }

        @Override
        public boolean hasFoodItems(int categoryId) {
            return simulateHasItems;
        }

        @Override
        public boolean delete(int categoryId) {
            return store.remove(categoryId) != null;
        }
    }

    private static class InMemoryFoodItemDAO extends FoodItemDAO {
        private final Map<Integer, FoodItem> store = new LinkedHashMap<>();
        private int seq = 1;

        @Override
        public Optional<FoodItem> findById(int itemId) {
            return Optional.ofNullable(store.get(itemId));
        }

        @Override
        public FoodItem create(FoodItem item) {
            item.setItemId(seq++);
            store.put(item.getItemId(), item);
            return item;
        }

        @Override
        public FoodItem update(FoodItem item) {
            store.put(item.getItemId(), item);
            return item;
        }

        @Override
        public boolean updateAvailability(int itemId, String status) {
            FoodItem item = store.get(itemId);
            if (item == null) {
                return false;
            }
            item.setAvailabilityStatus(status);
            return true;
        }
    }

    @Test
    void createFoodItemShouldValidatePriceAndCategory() {
        InMemoryCategoryDAO categoryDAO = new InMemoryCategoryDAO();
        categoryDAO.seed("Breakfast");
        InMemoryFoodItemDAO foodDAO = new InMemoryFoodItemDAO();
        FoodItemService service = new FoodItemService(categoryDAO, foodDAO);

        FoodItem created = service.createFoodItem(
                "Masala Dosa", "Crispy dosa", 1, new BigDecimal("55"), "", "AVAILABLE", true);
        assertEquals(1, created.getItemId());
        assertEquals(new BigDecimal("55.00"), created.getPrice());
        assertEquals("assets/images/default-food.svg", created.getImagePath());

        AppException badPrice = assertThrows(AppException.class, () ->
                service.createFoodItem("Tea", "Hot", 1, BigDecimal.ZERO, null, "AVAILABLE", false));
        assertEquals(400, badPrice.getStatusCode());

        AppException missingCat = assertThrows(AppException.class, () ->
                service.createFoodItem("Tea", "Hot", 99, new BigDecimal("15"), null, "AVAILABLE", false));
        assertEquals(400, missingCat.getStatusCode());
    }

    @Test
    void deleteCategoryWithItemsShouldThrowConflict() {
        InMemoryCategoryDAO categoryDAO = new InMemoryCategoryDAO();
        categoryDAO.seed("Snacks");
        categoryDAO.simulateHasItems = true;

        FoodItemService service = new FoodItemService(categoryDAO, new InMemoryFoodItemDAO());
        AppException ex = assertThrows(AppException.class, () -> service.deleteCategory(1));
        assertEquals(409, ex.getStatusCode());
    }
}
