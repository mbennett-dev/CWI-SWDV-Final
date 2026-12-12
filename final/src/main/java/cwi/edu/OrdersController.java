package cwi.edu;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import cwi.edu.data.Order;
import cwi.edu.data.OrderItem;
import cwi.edu.data.OrderStore;
import io.javalin.http.BadRequestResponse;
import io.javalin.http.Context;

public class OrdersController {
    private final OrderStore store;

    public OrdersController(OrderStore store) {
        this.store = store;
    }

    public void getOrders(Context ctx) {
        ctx.render("jte/orders.jte", Map.of("orders", store.getUserOrders(userId(ctx))));
    }

    public void createOrder(Context ctx) {
        int id = store.createOrder(userId(ctx));
        ctx.redirect("/orders/" + id);
    }

    public void getOrder(Context ctx) {
        int id = positiveInt(ctx.pathParam("id"), "Order id");
        Order order = store.getOrder(id, userId(ctx));
        ctx.render("jte/order.jte", Map.of("order", order, "items", store.getOrderItems(id, userId(ctx))));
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
        if (total.compareTo(OrderStore.MAX_AMOUNT) > 0) {
            throw new BadRequestResponse("Item total exceeds the supported amount");
        }
        OrderItem item = new OrderItem();
        item.setOrderId(id);
        item.setItemName(name);
        item.setItemDescription(description);
        item.setItemPrice(price);
        item.setQuantity(quantity);
        item.setTotal(total);
        store.createOrderItem(item, userId(ctx));
        ctx.redirect("/orders/" + id);
    }

    public void deleteOrderItem(Context ctx) {
        int id = positiveInt(ctx.pathParam("id"), "Item id");
        int orderId = store.deleteOrderItem(id, userId(ctx));
        ctx.redirect("/orders/" + orderId);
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
