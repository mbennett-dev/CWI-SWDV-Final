package cwi.edu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;

import cwi.edu.data.OrderStore;
import cwi.edu.data.User;
import io.javalin.testtools.JavalinTest;

class OrdersTest {
    @Test
    void showsOrderNumbersStartingAtOneForEachUser() throws Exception {
        OrderStore store = new TestOrders();
        JavalinTest.test(Main.createApp(users(), new OrdersController(store)), (app, ignored) -> {
            String origin = "http://localhost:" + app.port();
            HttpClient alice = client();
            HttpClient bob = client();
            send(alice, origin, "POST", "/account", "username=alice&password=secret");
            send(bob, origin, "POST", "/account", "username=bob&password=secret");

            String aliceFirst = send(alice, origin, "POST", "/orders", "")
                .headers().firstValue("location").orElseThrow();
            String bobFirst = send(bob, origin, "POST", "/orders", "")
                .headers().firstValue("location").orElseThrow();
            String aliceSecond = send(alice, origin, "POST", "/orders", "")
                .headers().firstValue("location").orElseThrow();
            String bobSecond = send(bob, origin, "POST", "/orders", "")
                .headers().firstValue("location").orElseThrow();

            for (HttpClient user : new HttpClient[] {alice, bob}) {
                String first = user == alice ? aliceFirst : bobFirst;
                String second = user == alice ? aliceSecond : bobSecond;
                String list = send(user, origin, "GET", "/orders", "").body();
                assertTrue(list.contains("href=\"" + first + "\">Order 1</a>"));
                assertTrue(list.contains("href=\"" + second + "\">Order 2</a>"));
                assertTrue(send(user, origin, "GET", first, "").body().contains("<h1>Order 1</h1>"));
                assertTrue(send(user, origin, "GET", second, "").body().contains("<h1>Order 2</h1>"));
            }
            assertEquals(404, send(alice, origin, "GET", bobFirst, "").statusCode());
        });
    }

    @Test
    void createsListsAndDeletesItemsWithAccurateTotalsAndEscapedHtml() throws Exception {
        OrderStore store = new TestOrders();
        JavalinTest.test(Main.createApp(users(), new OrdersController(store)), (app, ignored) -> {
            String origin = "http://localhost:" + app.port();
            HttpClient client = client();
            assertEquals(302, send(client, origin, "POST", "/account", "username=alice&password=secret").statusCode());
            assertTrue(send(client, origin, "GET", "/orders", "").body().contains("You have no orders yet."));
            HttpResponse<String> create = send(client, origin, "POST", "/orders", "userId=2&totalAmount=999");
            assertEquals(302, create.statusCode());
            String path = create.headers().firstValue("location").orElseThrow();
            int id = Integer.parseInt(path.substring("/orders/".length()));
            assertEquals(42, store.getOrder(id, 42).getUserId());
            assertTrue(send(client, origin, "GET", path, "").body().contains("This order has no items."));

            assertEquals(302, send(client, origin, "POST", path + "/items",
                "itemName=%3Cscript%3Ealert%281%29%3C%2Fscript%3E&itemDescription=Test"
                    + "&itemPrice=12.34&quantity=2&total=1&orderId=999").statusCode());
            var first = store.getOrderItems(id, 42).get(0);
            assertEquals(new BigDecimal("24.68"), first.getTotal());
            assertEquals(new BigDecimal("24.68"), store.getOrder(id, 42).getTotalAmount());
            HttpResponse<String> detail = send(client, origin, "GET", path, "");
            assertEquals(200, detail.statusCode());
            assertTrue(detail.body().contains("href=\"/styles.css\""));
            assertTrue(detail.body().contains("&lt;script&gt;"));
            assertFalse(detail.body().contains("<script>"));
            assertTrue(detail.body().contains("action=\"/orders/items/" + first.getOrderItemId() + "/delete\""));
            assertTrue(send(client, origin, "GET", "/orders", "").body().contains("href=\"" + path + "\""));

            assertEquals(302, send(client, origin, "POST", path + "/items",
                "itemName=Second&itemPrice=0.10&quantity=3").statusCode());
            assertEquals(new BigDecimal("24.98"), store.getOrder(id, 42).getTotalAmount());
            assertEquals(302, send(client, origin, "POST",
                "/orders/items/" + first.getOrderItemId() + "/delete", "").statusCode());
            assertEquals(new BigDecimal("0.30"), store.getOrder(id, 42).getTotalAmount());
            int secondId = store.getOrderItems(id, 42).get(0).getOrderItemId();
            HttpResponse<String> deleted = send(client, origin, "DELETE", "/orders/items/" + secondId, "");
            assertEquals(302, deleted.statusCode());
            assertEquals(path, deleted.headers().firstValue("location").orElseThrow());
            assertTrue(store.getOrderItems(id, 42).isEmpty());
            assertEquals(new BigDecimal("0.00"), store.getOrder(id, 42).getTotalAmount());
        });
    }

    @Test
    void preventsAccessToOtherUsersOrdersAndRejectsInvalidItems() throws Exception {
        OrderStore store = new TestOrders();
        JavalinTest.test(Main.createApp(users(), new OrdersController(store)), (app, ignored) -> {
            String origin = "http://localhost:" + app.port();
            HttpClient alice = client();
            send(alice, origin, "POST", "/account", "username=alice&password=secret");
            String path = send(alice, origin, "POST", "/orders", "").headers().firstValue("location").orElseThrow();
            int id = Integer.parseInt(path.substring("/orders/".length()));
            for (String invalid : new String[] {
                    "itemName=&itemPrice=1&quantity=1",
                    "itemName=Item&itemPrice=-1&quantity=1",
                    "itemName=Item&itemPrice=1.001&quantity=1",
                    "itemName=Item&itemPrice=1&quantity=0",
                    "itemName=Item&itemPrice=1&quantity=2147483648",
                    "itemName=Item&itemPrice=9999999999999.99&quantity=2"}) {
                assertEquals(400, send(alice, origin, "POST", path + "/items", invalid).statusCode());
            }
            assertTrue(store.getOrderItems(id, 42).isEmpty());
            send(alice, origin, "POST", path + "/items", "itemName=Item&itemPrice=1&quantity=1");
            int itemId = store.getOrderItems(id, 42).get(0).getOrderItemId();
            for (String username : new String[] {"bob", "admin"}) {
                HttpClient other = client();
                assertEquals(302, send(other, origin, "POST", "/account",
                    "username=" + username + "&password=secret").statusCode());
                assertFalse(send(other, origin, "GET", "/orders", "").body().contains("href=\"" + path + "\""));
                assertEquals(404, send(other, origin, "GET", path, "").statusCode());
                assertEquals(404, send(other, origin, "POST", path + "/items",
                    "itemName=Other&itemPrice=1&quantity=1").statusCode());
                assertEquals(404, send(other, origin, "DELETE", "/orders/items/" + itemId, "").statusCode());
                assertEquals(404, send(other, origin, "POST", "/orders/items/" + itemId + "/delete", "").statusCode());
            }
            assertEquals(1, store.getOrderItems(id, 42).size());
            assertEquals(400, send(alice, origin, "GET", "/orders/not-an-id", "").statusCode());
        });
    }

    @Test
    void everyOrderRouteRequiresRoleBasedAuthentication() throws Exception {
        JavalinTest.test(Main.createApp(users()), (app, ignored) -> {
            String origin = "http://localhost:" + app.port();
            for (String[] route : new String[][] {
                    {"GET", "/orders"}, {"POST", "/orders"}, {"GET", "/orders/1"},
                    {"POST", "/orders/1/items"}, {"DELETE", "/orders/items/1"},
                    {"POST", "/orders/items/1/delete"}}) {
                HttpResponse<String> response = send(client(), origin, route[0], route[1], "");
                assertEquals(302, response.statusCode());
                assertEquals("/unauthorized.html", response.headers().firstValue("location").orElseThrow());
            }
        });
    }

    static UsersController users() {
        return new UsersController() {
            @Override
            public User authenticateUser(String username, String password) {
                if (!"secret".equals(password)) {
                    return null;
                }
                int id;
                String role;
                if ("alice".equals(username)) {
                    id = 42;
                    role = "CUSTOMER";
                } else if ("bob".equals(username)) {
                    id = 2;
                    role = "CUSTOMER";
                } else if ("admin".equals(username)) {
                    id = 7;
                    role = "ADMIN";
                } else {
                    return null;
                }
                return new User(id, username, "unused", username + "@example.com", username, "User", role);
            }
        };
    }

    static HttpClient client() {
        return HttpClient.newBuilder()
            .cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL)).build();
    }

    static HttpResponse<String> send(HttpClient client, String origin, String method, String path,
            String body) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create(origin + path))
            .header("Content-Type", "application/x-www-form-urlencoded")
            .method(method, body.isEmpty() ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    }
}
