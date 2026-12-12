package cwi.edu;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import cwi.edu.data.Order;
import cwi.edu.data.OrderItem;
import cwi.edu.data.OrderStore;
import io.javalin.http.NotFoundResponse;

final class TestOrders extends OrderStore {
    private final Map<Integer, Order> orders = new LinkedHashMap<>();
    private final Map<Integer, List<OrderItem>> items = new LinkedHashMap<>();
    private int nextOrderId = 1;
    private int nextItemId = 1;

    @Override
    public List<Order> getUserOrders(int userId) {
        return orders.values().stream().filter(order -> order.getUserId() == userId).toList();
    }

    @Override
    public Order getOrder(int id, int userId) {
        Order order = orders.get(id);
        if (order == null || order.getUserId() != userId) {
            throw new NotFoundResponse("Order not found");
        }
        return order;
    }

    @Override
    public List<OrderItem> getOrderItems(int id, int userId) {
        getOrder(id, userId);
        return List.copyOf(items.get(id));
    }

    @Override
    public int createOrder(int userId) {
        Order order = new Order();
        order.setOrderId(nextOrderId++);
        order.setUserId(userId);
        order.setUserOrderNumber(getUserOrders(userId).size() + 1L);
        order.setOrderDate(LocalDateTime.now());
        order.setTotalAmount(new BigDecimal("0.00"));
        orders.put(order.getOrderId(), order);
        items.put(order.getOrderId(), new ArrayList<>());
        return order.getOrderId();
    }

    @Override
    public void createOrderItem(OrderItem item, int userId) {
        Order order = getOrder(item.getOrderId(), userId);
        item.setOrderItemId(nextItemId++);
        items.get(item.getOrderId()).add(item);
        order.setTotalAmount(order.getTotalAmount().add(item.getTotal()));
    }

    @Override
    public int deleteOrderItem(int id, int userId) {
        for (Order order : getUserOrders(userId)) {
            var iterator = items.get(order.getOrderId()).iterator();
            while (iterator.hasNext()) {
                OrderItem item = iterator.next();
                if (item.getOrderItemId() == id) {
                    iterator.remove();
                    order.setTotalAmount(order.getTotalAmount().subtract(item.getTotal()));
                    return order.getOrderId();
                }
            }
        }
        throw new NotFoundResponse("Order item not found");
    }

    static io.javalin.Javalin app(UsersController users) {
        return Main.createApp(users, new OrdersController(new TestOrders()));
    }
}
