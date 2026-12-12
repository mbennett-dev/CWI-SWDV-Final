package cwi.edu;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;

import cwi.edu.data.MyBatisConfig;
import cwi.edu.data.Order;
import cwi.edu.data.OrderItem;
import cwi.edu.data.OrderItemMapper;
import cwi.edu.data.OrderMapper;
import io.javalin.http.BadRequestResponse;
import io.javalin.http.Context;
import io.javalin.http.NotFoundResponse;

public class OrdersController {
    static final BigDecimal MAX_AMOUNT = new BigDecimal("9999999999999.99");
    private final Supplier<SqlSessionFactory> factory;

    public OrdersController() {
        this(MyBatisConfig::getSqlSessionFactory);
    }

    OrdersController(Supplier<SqlSessionFactory> factory) {
        this.factory = factory;
    }

    public void getOrders(Context ctx) {
        ctx.render("jte/orders.jte", Map.of("orders", getUserOrders(userId(ctx))));
    }

    public void createOrder(Context ctx) {
        int id = createOrder(userId(ctx));
        ctx.redirect("/orders/" + id);
    }

    public void getOrder(Context ctx) {
        int id = positiveInt(ctx.pathParam("id"), "Order id");
        Order order = getOrder(id, userId(ctx));
        ctx.render("jte/order.jte", Map.of("order", order, "items", getOrderItems(id, userId(ctx))));
    }

    public void createOrderItem(Context ctx) {
        int id = positiveInt(ctx.pathParam("id"), "Order id");
        String name = ctx.formParam("itemName");
        String description = ctx.formParam("itemDescription");
        if (name == null || name.isBlank() || name.length() > 255) {
            throw new BadRequestResponse("Item name is required and must be at most 255 characters");
        }
        if (description != null && description.getBytes(StandardCharsets.UTF_8).length > 65535) {
            throw new BadRequestResponse("Item description is too long");
        }
        int quantity = positiveInt(ctx.formParam("quantity"), "Quantity");
        BigDecimal price;
        String input = ctx.formParam("itemPrice");
        if (input == null || !input.matches("\\d{1,13}(\\.\\d{1,2})?")) {
            throw new BadRequestResponse("Price must be a non-negative amount with at most two decimal places");
        }
        price = new BigDecimal(input).setScale(2, RoundingMode.UNNECESSARY);
        BigDecimal total = price.multiply(BigDecimal.valueOf(quantity));
        if (total.compareTo(MAX_AMOUNT) > 0) {
            throw new BadRequestResponse("Item total exceeds the supported amount");
        }
        OrderItem item = new OrderItem();
        item.setOrderId(id);
        item.setItemName(name);
        item.setItemDescription(description);
        item.setItemPrice(price);
        item.setQuantity(quantity);
        item.setTotal(total);
        createOrderItem(item, userId(ctx));
        ctx.redirect("/orders/" + id);
    }

    public void deleteOrderItem(Context ctx) {
        int id = positiveInt(ctx.pathParam("id"), "Item id");
        int orderId = deleteOrderItem(id, userId(ctx));
        ctx.redirect("/orders/" + orderId);
    }

    List<Order> getUserOrders(int userId) {
        try (SqlSession session = factory.get().openSession()) {
            return session.getMapper(OrderMapper.class).getUserOrders(userId);
        }
    }

    Order getOrder(int id, int userId) {
        try (SqlSession session = factory.get().openSession()) {
            Order order = session.getMapper(OrderMapper.class).getOrder(id, userId);
            if (order == null) {
                throw new NotFoundResponse("Order not found");
            }
            return order;
        }
    }

    List<OrderItem> getOrderItems(int id, int userId) {
        try (SqlSession session = factory.get().openSession()) {
            if (session.getMapper(OrderMapper.class).getOrder(id, userId) == null) {
                throw new NotFoundResponse("Order not found");
            }
            return session.getMapper(OrderItemMapper.class).getOrderItems(id);
        }
    }

    int createOrder(int userId) {
        try (SqlSession session = factory.get().openSession()) {
            Order order = new Order();
            order.setUserId(userId);
            if (session.getMapper(OrderMapper.class).insert(order) != 1 || order.getOrderId() <= 0) {
                throw new IllegalStateException("Order insert failed");
            }
            session.commit();
            return order.getOrderId();
        }
    }

    void createOrderItem(OrderItem item, int userId) {
        try (SqlSession session = factory.get().openSession()) {
            OrderMapper orders = session.getMapper(OrderMapper.class);
            Order order = orders.lockOrder(item.getOrderId(), userId);
            if (order == null) {
                throw new NotFoundResponse("Order not found");
            }
            if (order.getTotalAmount().add(item.getTotal()).compareTo(MAX_AMOUNT) > 0) {
                throw new BadRequestResponse("Order total exceeds the supported amount");
            }
            if (session.getMapper(OrderItemMapper.class).insert(item) != 1
                    || item.getOrderItemId() <= 0 || orders.updateTotal(item.getOrderId()) != 1) {
                throw new IllegalStateException("Order item insert failed");
            }
            session.commit();
        }
    }

    int deleteOrderItem(int id, int userId) {
        try (SqlSession session = factory.get().openSession()) {
            OrderItemMapper items = session.getMapper(OrderItemMapper.class);
            OrderItem item = items.getOwnedItem(id, userId);
            if (item == null) {
                throw new NotFoundResponse("Order item not found");
            }
            OrderMapper orders = session.getMapper(OrderMapper.class);
            if (orders.lockOrder(item.getOrderId(), userId) == null) {
                throw new NotFoundResponse("Order not found");
            }
            if (items.delete(id, item.getOrderId()) != 1) {
                throw new NotFoundResponse("Order item not found");
            }
            if (orders.updateTotal(item.getOrderId()) != 1) {
                throw new IllegalStateException("Order total update failed");
            }
            session.commit();
            return item.getOrderId();
        }
    }

    private static int userId(Context ctx) {
        return ctx.attribute("user-id");
    }

    private static int positiveInt(String value, String field) {
        try {
            int number = Integer.parseInt(value);
            if (number > 0) {
                return number;
            }
        } catch (NumberFormatException e) {
            throw new BadRequestResponse(field + " must be a positive integer");
        }
        throw new BadRequestResponse(field + " must be a positive integer");
    }
}
