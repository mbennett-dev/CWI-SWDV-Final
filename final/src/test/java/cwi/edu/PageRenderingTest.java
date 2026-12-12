package cwi.edu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import cwi.edu.data.User;
import io.javalin.testtools.JavalinTest;

class PageRenderingTest {
    @Test
    void servesPublicHtmlPages() throws Exception {
        JavalinTest.test(Main.createApp(new UsersController()), (app, ignored) -> {
            HttpClient client = HttpClient.newHttpClient();
            String origin = "http://localhost:" + app.port();
            String[][] pages = {
                {"/index.html", "Register Here"},
                {"/login.html", "Login Here"},
                {"/unauthorized.html", "Login Failed"}
            };
            HttpResponse<String> root = client.send(
                HttpRequest.newBuilder(URI.create(origin + "/")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
            assertEquals(302, root.statusCode());
            assertEquals("/index.html", root.headers().firstValue("location").orElseThrow());
            for (String[] page : pages) {
                HttpResponse<String> response = client.send(
                    HttpRequest.newBuilder(URI.create(origin + page[0])).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
                assertEquals(200, response.statusCode());
                assertTrue(response.body().contains(page[1]));
                assertTrue(response.body().contains("href=\"/styles.css\""));
                if (page[0].endsWith(".html")) {
                    try (var resource = getClass().getResourceAsStream("/public" + page[0])) {
                        assertEquals(new String(resource.readAllBytes(), StandardCharsets.UTF_8), response.body());
                    }
                }
                if (page[0].equals("/") || page[0].equals("/index.html")) {
                    assertTrue(response.body().contains("action=\"/register\""));
                    assertTrue(response.body().contains("name=\"email\""));
                    assertTrue(response.body().contains("name=\"firstName\""));
                    assertTrue(response.body().contains("name=\"lastName\""));
                    assertTrue(response.body().contains("href=\"/login.html\""));
                    assertFalse(response.body().contains("<script"));
                }
                if (page[0].equals("/login.html")) {
                    assertTrue(response.body().contains("action=\"/account\""));
                    assertTrue(response.body().contains("href=\"/index.html\""));
                }
                if (page[0].equals("/unauthorized.html")) {
                    assertTrue(response.body().contains("href=\"/login.html\""));
                }
                assertTrue(response.headers().firstValue("content-type").orElseThrow().contains("text/html"));
            }
            HttpResponse<String> css = client.send(
                HttpRequest.newBuilder(URI.create(origin + "/styles.css")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
            assertEquals(200, css.statusCode());
            assertTrue(css.headers().firstValue("content-type").orElseThrow().contains("text/css"));
        });
    }

    @Test
    void rendersOrdersForLoggedInUser() throws Exception {
        UsersController controller = new UsersController() {
            @Override
            public User authenticateUser(String username, String password) {
                return new User(1, "alice", "unused", "alice@example.com", "Alice", "Smith", "CUSTOMER");
            }
        };
        JavalinTest.test(TestOrders.app(controller), (app, ignored) -> {
            HttpClient client = HttpClient.newBuilder()
                .cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL)).build();
            String origin = "http://localhost:" + app.port();
            HttpResponse<String> login = client.send(
                HttpRequest.newBuilder(URI.create(origin + "/account"))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString("username=alice&password=secret")).build(),
                HttpResponse.BodyHandlers.ofString());
            assertEquals(302, login.statusCode());
            HttpResponse<String> account = client.send(
                HttpRequest.newBuilder(URI.create(origin + "/account")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
            assertTrue(account.body().contains("href=\"/styles.css\""));
            HttpResponse<String> orders = client.send(
                HttpRequest.newBuilder(URI.create(origin + "/orders")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
            assertEquals(200, orders.statusCode());
            assertTrue(orders.body().contains("href=\"/styles.css\""));
            assertTrue(orders.body().contains("You have no orders yet."));
            assertTrue(orders.body().contains("<a href=\"/account\">Back to account</a>"));
        });
    }
}
