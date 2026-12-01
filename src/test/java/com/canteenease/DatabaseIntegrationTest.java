package com.canteenease;

import com.canteenease.dao.FoodCategoryDAO;
import com.canteenease.dao.FoodItemDAO;
import com.canteenease.model.FoodCategory;
import com.canteenease.model.FoodItem;
import com.canteenease.model.Order;
import com.canteenease.model.User;
import com.canteenease.service.AuthenticationService;
import com.canteenease.service.DashboardService;
import com.canteenease.service.FoodItemService;
import com.canteenease.service.OrderService;
import com.canteenease.util.AppException;
import com.canteenease.util.DBUtil;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * End-to-end JDBC integration tests running all real DAOs, SQL queries,
 * transactions, and business rules against embedded H2 in MySQL mode.
 */
class DatabaseIntegrationTest {

    @BeforeAll
    static void setupInMemoryDatabase() throws Exception {
        System.setProperty("canteenease.db.url",
                "jdbc:h2:mem:canteenease_it;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
        System.setProperty("canteenease.db.user", "sa");
        System.setProperty("canteenease.db.password", "");

        try (Connection conn = DBUtil.getConnection()) {
            assertFalse(conn.isClosed());
        }
    }

    @Test
    void fullStudentAndStaffWorkflowAgainstRealDatabaseShouldSucceed() {
        AuthenticationService authService = new AuthenticationService();
        FoodItemService foodService = new FoodItemService();
        OrderService orderService = new OrderService();
        DashboardService dashboardService = new DashboardService();

        // 1. Seeded staff account can log in
        User staff = authService.login("staff@canteenease.edu", "Staff@123");
        assertEquals("STAFF", staff.getRole());

        // 2. Seeded categories & menu items load properly
        List<FoodCategory> categories = foodService.getAllCategories();
        assertEquals(5, categories.size());
        List<FoodItem> availableMenu = foodService.getAvailableMenu(null, "Dosa");
        assertFalse(availableMenu.isEmpty());
        FoodItem dosa = availableMenu.get(0);

        // 3. Register student
        User student = authService.registerStudent(
                "Ananya Verma", "ananya@college.edu", "Student@123", "22CS045", "CSE");
        assertEquals("STUDENT", student.getRole());

        // 4. Student places an order -> token ORD-000101, authoritative DB price
        Order order = orderService.placeOrder(student.getUserId(),
                List.of(new OrderService.CartLine(dosa.getItemId(), 2)));
        assertEquals("ORD-000101", order.getOrderCode());
        assertEquals("RECEIVED", order.getOrderStatus());
        assertEquals(dosa.getPrice().multiply(BigDecimal.valueOf(2)), order.getTotalAmount());

        // 5. Staff processes order: RECEIVED -> PREPARING -> READY -> COLLECTED
        Order preparing = orderService.updateOrderStatusByStaff(order.getOrderId(), "PREPARING");
        assertEquals("PREPARING", preparing.getOrderStatus());

        // Student cannot cancel once PREPARING
        assertThrows(AppException.class,
                () -> orderService.cancelStudentOrder(student.getUserId(), order.getOrderId()));

        Order ready = orderService.updateOrderStatusByStaff(order.getOrderId(), "READY");
        assertEquals("READY", ready.getOrderStatus());

        Order collected = orderService.updateOrderStatusByStaff(order.getOrderId(), "COLLECTED");
        assertEquals("COLLECTED", collected.getOrderStatus());
        assertEquals("PAID", collected.getPaymentStatus());

        // 6. Dashboard summary reflects completed order & sales
        Map<String, Object> summary = dashboardService.getDailyDashboardSummary();
        assertEquals(1, summary.get("totalOrdersToday"));
        assertEquals(1, summary.get("completedOrders"));
        assertEquals(order.getTotalAmount(), summary.get("totalSalesToday"));

        // 7. Staff adds a new item and marks an item unavailable
        FoodItem newItem = foodService.createFoodItem(
                "Filter Coffee", "South Indian filter kaapi", categories.get(3).getCategoryId(),
                new BigDecimal("25.00"), null, "AVAILABLE", true);
        assertEquals("AVAILABLE", newItem.getAvailabilityStatus());
        foodService.updateAvailability(newItem.getItemId(), "UNAVAILABLE");
        assertTrue(foodService.getAvailableMenu(null, "Filter Coffee").isEmpty());
    }
}
