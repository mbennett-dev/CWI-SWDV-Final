package cwi.edu.data;

import java.math.BigDecimal;
import java.util.List;
import java.util.function.Supplier;

import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;

import io.javalin.http.BadRequestResponse;
import io.javalin.http.NotFoundResponse;

public class OrderStore {
    public static final BigDecimal MAX_AMOUNT = new BigDecimal("9999999999999.99");
    private final Supplier<SqlSessionFactory> factory;

    public OrderStore() {
        this(MyBatisConfig::getSqlSessionFactory);
    }

    public OrderStore(Supplier<SqlSessionFactory> factory) {
        this.factory = factory;
    }

    public List<Order> getUserOrders(int userId) {
        try (SqlSession session = factory.get().openSession()) {
            return session.getMapper(OrderMapper.class).getUserOrders(userId);
        }
    }

    public Order getOrder(int id, int userId) {
        try (SqlSession session = factory.get().openSession()) {
            Order order = session.getMapper(OrderMapper.class).getOrder(id, userId);
            if (order == null) {
                throw new NotFoundResponse("Order not found");
            }
            return order;
        }
    }

    public List<OrderItem> getOrderItems(int id, int userId) {
        try (SqlSession session = factory.get().openSession()) {
            if (session.getMapper(OrderMapper.class).getOrder(id, userId) == null) {
                throw new NotFoundResponse("Order not found");
            }
            return session.getMapper(OrderItemMapper.class).getOrderItems(id);
        }
    }

    public int createOrder(int userId) {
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

    public void createOrderItem(OrderItem item, int userId) {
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

    public int deleteOrderItem(int id, int userId) {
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
}
