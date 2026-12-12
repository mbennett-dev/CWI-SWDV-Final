package cwi.edu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.mindrot.jbcrypt.BCrypt;

import cwi.edu.data.User;
import io.javalin.testtools.JavalinTest;

class LoginTest {
    private static final String PASSWORD_HASH = BCrypt.hashpw("secret", BCrypt.gensalt());

    @Test
    void successfulLoginStoresUserAndRoleWithoutSession() throws Exception {
        JavalinTest.test(TestOrders.app(testController()), (app, ignored) -> {
            CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
            HttpClient client = HttpClient.newBuilder().cookieHandler(cookies).build();
            String origin = "http://localhost:" + app.port();

            HttpResponse<String> login = login(client, origin, "alice", "secret");
            assertEquals(302, login.statusCode());
            assertEquals("/account", login.headers().firstValue("location").orElseThrow());
            HttpResponse<String> account = get(client, origin + "/account");
            assertEquals(200, account.statusCode());
            assertTrue(account.body().contains("Welcome to your account."));
            assertEquals(200, get(client, origin + "/orders").statusCode());
            String cookie = cookies.getCookieStore().getCookies().stream()
                .filter(c -> c.getName().equals("javalin-cookie-store"))
                .findFirst().orElseThrow().getValue();
            String contents = new String(Base64.getDecoder().decode(cookie), StandardCharsets.UTF_8);
            assertTrue(contents.contains("\"user-id\":\"42\""));
            assertTrue(contents.contains("\"user-role\":\"CUSTOMER\""));
            assertFalse(cookies.getCookieStore().getCookies().stream()
                .anyMatch(c -> c.getName().equals("JSESSIONID")));
        });
    }

    @Test
    void badPasswordAndUsernameClearExistingLogin() throws Exception {
        JavalinTest.test(TestOrders.app(testController()), (app, ignored) -> {
            String origin = "http://localhost:" + app.port();
            for (String[] credentials : new String[][] {
                    {"alice", "wrong"}, {"missing", "secret"}, {"alice", "a".repeat(73)}}) {
                CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
                HttpClient client = HttpClient.newBuilder().cookieHandler(cookies).build();
                assertEquals(302, login(client, origin, "alice", "secret").statusCode());

                assertEquals(401, login(client, origin, credentials[0], credentials[1]).statusCode());
                assertFalse(cookies.getCookieStore().getCookies().stream()
                    .anyMatch(c -> c.getName().equals("javalin-cookie-store")));
                HttpResponse<String> account = get(client, origin + "/account");
                assertEquals(302, account.statusCode());
                assertEquals("/unauthorized.html", account.headers().firstValue("location").orElseThrow());
                HttpResponse<String> orders = get(client, origin + "/orders");
                assertEquals(302, orders.statusCode());
                assertEquals("/unauthorized.html", orders.headers().firstValue("location").orElseThrow());
            }
        });
    }

    @Test
    void accountRequiresAuthenticationCookie() throws Exception {
        JavalinTest.test(Main.createApp(testController()), (app, ignored) -> {
            HttpClient client = HttpClient.newHttpClient();
            HttpResponse<String> account = get(client, "http://localhost:" + app.port() + "/account");
            assertEquals(302, account.statusCode());
            assertEquals("/unauthorized.html", account.headers().firstValue("location").orElseThrow());
        });
    }

    @Test
    void logoutClearsAuthenticationCookie() throws Exception {
        JavalinTest.test(Main.createApp(testController()), (app, ignored) -> {
            CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
            HttpClient client = HttpClient.newBuilder().cookieHandler(cookies).build();
            String origin = "http://localhost:" + app.port();
            assertEquals(302, login(client, origin, "alice", "secret").statusCode());
            assertTrue(get(client, origin + "/account").body().contains("action=\"/logout\" method=\"POST\""));

            HttpResponse<String> logout = client.send(
                HttpRequest.newBuilder(URI.create(origin + "/logout"))
                    .POST(HttpRequest.BodyPublishers.noBody()).build(),
                HttpResponse.BodyHandlers.ofString());
            assertEquals(302, logout.statusCode());
            assertEquals("/login.html", logout.headers().firstValue("location").orElseThrow());
            assertFalse(cookies.getCookieStore().getCookies().stream()
                .anyMatch(c -> c.getName().equals("javalin-cookie-store")));
            for (String page : new String[] {"/account", "/orders"}) {
                HttpResponse<String> response = get(client, origin + page);
                assertEquals(302, response.statusCode());
                assertEquals("/unauthorized.html", response.headers().firstValue("location").orElseThrow());
            }
        });
    }

    private static UsersController testController() {
        return new UsersController() {
            @Override
            User findByUsername(String username) {
                if ("alice".equals(username)) {
                    return new User(42, "alice", PASSWORD_HASH, "alice@example.com",
                        "Alice", "Smith", "CUSTOMER");
                }
                return null;
            }
        };
    }

    private static HttpResponse<String> login(HttpClient client, String origin,
            String username, String password) throws Exception {
        String body = "username=" + URLEncoder.encode(username, StandardCharsets.UTF_8)
            + "&password=" + URLEncoder.encode(password, StandardCharsets.UTF_8);
        return client.send(HttpRequest.newBuilder(URI.create(origin + "/account"))
            .header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    }

    private static HttpResponse<String> get(HttpClient client, String url) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create(url)).GET().build(),
            HttpResponse.BodyHandlers.ofString());
    }
}
