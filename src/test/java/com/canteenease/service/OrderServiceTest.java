package com.canteenease.service;

import com.canteenease.dao.FoodItemDAO;
import com.canteenease.dao.OrderDAO;
import com.canteenease.model.FoodItem;
import com.canteenease.model.Order;
import com.canteenease.model.OrderItem;
import com.canteenease.util.AppException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class OrderServiceTest {

    private static class StubFoodItemDAO extends FoodItemDAO {
        final Map<Integer, FoodItem> items = new HashMap<>();

        void put(int id, String name, String price, String status) {
            FoodItem fi = new FoodItem();
            fi.setItemId(id);
            fi.setItemName(name);
            fi.setPrice(new BigDecimal(price));
            fi.setAvailabilityStatus(status);
            items.put(id, fi);
        }

        @Override
        public Optional<FoodItem> findById(int itemId) {
            return Optional.ofNullable(items.get(itemId));
        }
    }

    private static class StubOrderDAO extends OrderDAO {
        final Map<Integer, Order> orders = new LinkedHashMap<>();
        int nextOrderId = 101;

        @Override
        public Order saveOrderTransaction(int studentId, List<OrderItem> resolvedItems, BigDecimal totalAmount) {
            int id = nextOrderId++;
            Order order = new Order();
            order.setOrderId(id);
            order.setOrderCode(OrderDAO.formatOrderCode(id));
            order.setStudentId(studentId);
            order.setOrderDate(new Timestamp(System.currentTimeMillis()));
            order.setTotalAmount(totalAmount);
            order.setOrderStatus("RECEIVED");
            order.setPaymentMethod("PAY_AT_COUNTER");
            order.setPaymentStatus("PENDING");
            order.setItems(new ArrayList<>(resolvedItems));
            orders.put(id, order);
            return order;
        }

        @Override
        public Optional<Order> findById(int orderId) {
            return Optional.ofNullable(orders.get(orderId));
        }

        @Override
        public Optional<Order> findByIdWithItems(int orderId) {
            return Optional.ofNullable(orders.get(orderId));
        }

        @Override
        public boolean updateStatus(int orderId, String nextStatus, String paymentStatus) {
            Order o = orders.get(orderId);
            if (o == null) {
                return false;
            }
            o.setOrderStatus(nextStatus);
            if (paymentStatus != null) {
                o.setPaymentStatus(paymentStatus);
            }
            return true;
        }
    }

    private StubFoodItemDAO foodDAO;
    private StubOrderDAO orderDAO;
    private OrderService orderService;

    @BeforeEach
    void setUp() {
        foodDAO = new StubFoodItemDAO();
        foodDAO.put(1, "Masala Dosa", "55.00", "AVAILABLE");
        foodDAO.put(2, "Masala Chai", "15.00", "AVAILABLE");
        foodDAO.put(3, "Sold Out Burger", "65.00", "UNAVAILABLE");
        orderDAO = new StubOrderDAO();
        orderService = new OrderService(orderDAO, foodDAO);
    }

    @Test
    void placeOrderShouldCalculateTotalFromDatabaseAndGenerateUniqueToken() {
        List<OrderService.CartLine> cart = Arrays.asList(
                new OrderService.CartLine(1, 2),
                new OrderService.CartLine(2, 3),
                new OrderService.CartLine(2, 1) // duplicate line merges cleanly -> qty 4
        );

        Order order = orderService.placeOrder(10, cart);

        assertEquals("ORD-000101", order.getOrderCode());
        assertEquals(new BigDecimal("170.00"), order.getTotalAmount()); // (55*2) + (15*4) = 170.00
        assertEquals("RECEIVED", order.getOrderStatus());
        assertEquals("PAY_AT_COUNTER", order.getPaymentMethod());
        assertEquals("PENDING", order.getPaymentStatus());
        assertEquals(2, order.getItems().size());
    }

    @Test
    void placeOrderShouldRejectEmptyCartNegativeQuantityAndUnavailableItem() {
        assertEquals(400, assertThrows(AppException.class,
                () -> orderService.placeOrder(10, Collections.emptyList())).getStatusCode());

        assertEquals(400, assertThrows(AppException.class,
                () -> orderService.placeOrder(10, List.of(new OrderService.CartLine(1, 0)))).getStatusCode());

        assertEquals(400, assertThrows(AppException.class,
                () -> orderService.placeOrder(10, List.of(new OrderService.CartLine(3, 1)))).getStatusCode());
    }

    @Test
    void studentCannotViewOrCancelAnotherStudentsOrder() {
        Order order = orderService.placeOrder(10, List.of(new OrderService.CartLine(1, 1)));

        assertEquals(403, assertThrows(AppException.class,
                () -> orderService.getStudentOrderDetails(99, order.getOrderId())).getStatusCode());

        assertEquals(403, assertThrows(AppException.class,
                () -> orderService.cancelStudentOrder(99, order.getOrderId())).getStatusCode());
    }

    @Test
    void studentCanCancelOnlyWhenReceived() {
        Order order = orderService.placeOrder(10, List.of(new OrderService.CartLine(1, 1)));
        Order cancelled = orderService.cancelStudentOrder(10, order.getOrderId());
        assertEquals("CANCELLED", cancelled.getOrderStatus());

        Order order2 = orderService.placeOrder(10, List.of(new OrderService.CartLine(2, 1)));
        orderService.updateOrderStatusByStaff(order2.getOrderId(), "PREPARING");

        assertEquals(400, assertThrows(AppException.class,
                () -> orderService.cancelStudentOrder(10, order2.getOrderId())).getStatusCode());
    }

    @Test
    void staffStatusTransitionsMustFollowValidSequence() {
        Order order = orderService.placeOrder(10, List.of(new OrderService.CartLine(1, 1)));
        int id = order.getOrderId();

        // Cannot jump RECEIVED -> READY or RECEIVED -> COLLECTED
        assertEquals(400, assertThrows(AppException.class,
                () -> orderService.updateOrderStatusByStaff(id, "READY")).getStatusCode());
        assertEquals(400, assertThrows(AppException.class,
                () -> orderService.updateOrderStatusByStaff(id, "COLLECTED")).getStatusCode());

        // Valid progression: RECEIVED -> PREPARING -> READY -> COLLECTED
        assertEquals("PREPARING", orderService.updateOrderStatusByStaff(id, "PREPARING").getOrderStatus());
        assertEquals("READY", orderService.updateOrderStatusByStaff(id, "READY").getOrderStatus());

        Order collected = orderService.updateOrderStatusByStaff(id, "COLLECTED");
        assertEquals("COLLECTED", collected.getOrderStatus());
        assertEquals("PAID", collected.getPaymentStatus());

        // Cannot revert COLLECTED -> PREPARING
        assertEquals(400, assertThrows(AppException.class,
                () -> orderService.updateOrderStatusByStaff(id, "PREPARING")).getStatusCode());
    }
}
