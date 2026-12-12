package cwi.edu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.http.HttpClient;

import org.junit.jupiter.api.Test;

import io.javalin.testtools.JavalinTest;

class OrdersControllerIntegrationTest {
    @Test
    void rejectedItemLeavesExistingOrderUnchanged() throws Exception {
        TestOrders store = new TestOrders();
        JavalinTest.test(Main.createApp(OrdersTest.users(), new OrdersController(store)), (app, ignored) -> {
            String origin = "http://localhost:" + app.port();
            HttpClient client = OrdersTest.client();
            assertEquals(302, OrdersTest.send(client, origin, "POST", "/account",
                "username=alice&password=secret").statusCode());
            String orderPath = OrdersTest.send(client, origin, "POST", "/orders", "")
                .headers().firstValue("location").orElseThrow();
            assertEquals(302, OrdersTest.send(client, origin, "POST", orderPath + "/items",
                "itemName=Book&itemPrice=4.25&quantity=2").statusCode());

            var invalid = OrdersTest.send(client, origin, "POST", orderPath + "/items",
                "itemName=Invalid&itemPrice=1.999&quantity=1");
            assertEquals(400, invalid.statusCode());
            var detail = OrdersTest.send(client, origin, "GET", orderPath, "");
            assertEquals(200, detail.statusCode());
            assertTrue(detail.body().contains("Book"));
            assertTrue(detail.body().contains("Total: 8.50"));
            int orderId = Integer.parseInt(orderPath.substring("/orders/".length()));
            assertEquals(1, store.getOrderItems(orderId, 42).size());
        });
    }
}
