package cwi.edu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.mindrot.jbcrypt.BCrypt;

import cwi.edu.data.User;
import io.javalin.testtools.JavalinTest;

class RegistrationTest {
    @Test
    void acceptsFormAndJsonRegistration() throws Exception {
        AtomicReference<User> saved = new AtomicReference<>();
        UsersController controller = new UsersController() {
            @Override
            void saveUser(User user) {
                user.setUserId(42);
                saved.set(user);
            }
        };
        JavalinTest.test(TestOrders.app(controller), (app, ignored) -> {
            String origin = "http://localhost:" + app.port();
            String[][] inputs = {
                {"application/x-www-form-urlencoded; charset=UTF-8",
                    "username=a%2Bb&password=s%2Becret&email=alice%40example.com"
                        + "&firstName=Alice&lastName=Smith&role=ADMIN"},
                {"application/json", "{\"username\":\"a+b\",\"password\":\"s+ecret\","
                    + "\"email\":\"alice@example.com\",\"firstName\":\"Alice\","
                    + "\"lastName\":\"Smith\",\"role\":\"ADMIN\"}"}
            };
            for (String[] input : inputs) {
                HttpClient client = HttpClient.newBuilder()
                    .cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL)).build();
                HttpResponse<String> response = client.send(
                    HttpRequest.newBuilder(URI.create(origin + "/register"))
                        .header("Content-Type", input[0])
                        .POST(HttpRequest.BodyPublishers.ofString(input[1])).build(),
                    HttpResponse.BodyHandlers.ofString());
                assertEquals(302, response.statusCode());
                String destination = input[0].startsWith("application/x-www-form-urlencoded")
                    ? "/account" : "/orders";
                assertEquals(destination, response.headers().firstValue("location").orElseThrow());
                assertEquals("a+b", saved.get().getUsername());
                assertEquals("alice@example.com", saved.get().getEmail());
                assertEquals("Alice", saved.get().getFirstName());
                assertEquals("Smith", saved.get().getLastName());
                assertEquals("CUSTOMER", saved.get().getRole());
                assertTrue(BCrypt.checkpw("s+ecret", saved.get().getPassword()));
                HttpResponse<String> page = client.send(
                    HttpRequest.newBuilder(URI.create(origin + destination)).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
                assertEquals(200, page.statusCode());
                if (destination.equals("/account")) {
                    assertTrue(page.body().contains("Welcome to your account."));
                }
            }
        });
    }

    @Test
    void invalidFormRendersErrorWithoutJavascript() throws Exception {
        JavalinTest.test(Main.createApp(new UsersController()), (app, ignored) -> {
            HttpClient client = HttpClient.newHttpClient();
            String origin = "http://localhost:" + app.port();
            HttpResponse<String> response = client.send(
                HttpRequest.newBuilder(URI.create(origin + "/register"))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString("username=alice")).build(),
                HttpResponse.BodyHandlers.ofString());
            assertEquals(400, response.statusCode());
            assertTrue(response.headers().firstValue("content-type").orElseThrow().contains("text/html"));
            assertTrue(response.body().contains("Username, email, first name and last name are required"));
        });
    }

    @Test
    void rejectsInvalidRegistrationAndIncompleteCookieForOrders() throws Exception {
        JavalinTest.test(Main.createApp(new UsersController()), (app, ignored) -> {
            HttpClient client = HttpClient.newHttpClient();
            String origin = "http://localhost:" + app.port();
            String valid = "{\"username\":\"alice\",\"password\":\"secret\","
                + "\"email\":\"alice@example.com\",\"firstName\":\"Alice\",\"lastName\":\"Smith\"}";

            assertEquals(400, post(client, origin, "{\"username\":\"alice\"}").statusCode());
            assertEquals(400, post(client, origin, valid.replace("secret", "a".repeat(73))).statusCode());

            HttpResponse<String> orders = client.send(
                HttpRequest.newBuilder(URI.create(origin + "/orders"))
                    .header("Cookie", "javalin-cookie-store=eyJ1c2VySWQiOjEsInJvbGUiOiJBRE1JTiJ9")
                    .GET().build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(302, orders.statusCode());
            assertEquals("/unauthorized.html", orders.headers().firstValue("location").orElseThrow());
        });
    }

    private static HttpResponse<String> post(HttpClient client, String origin, String json) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create(origin + "/register"))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(json)).build(), HttpResponse.BodyHandlers.ofString());
    }
}
