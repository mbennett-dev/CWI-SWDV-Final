package cwi.edu;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;

import cwi.edu.data.User;
import io.javalin.Javalin;
import io.javalin.testtools.JavalinTest;

class AuthControllerTest {
    @Test
    void checksRoleAndUserIdFromCookieStore() throws Exception {
        JavalinTest.test(Javalin.create(config -> {
            config.routes.beforeMatched(AuthController::authorize);
            config.routes.post("/issue", ctx -> {
                AuthController.start(ctx, new User(42, "alice", "unused", "", "", "", "CUSTOMER"));
                ctx.status(204);
            });
            config.routes.get("/customer", ctx -> ctx.result("Allowed"), AppRole.CUSTOMER);
            config.routes.get("/admin", ctx -> ctx.result("Allowed"), AppRole.ADMIN);
        }), (app, ignored) -> {
            CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
            HttpClient client = HttpClient.newBuilder().cookieHandler(cookies).build();
            String origin = "http://localhost:" + app.port();
            assertEquals(204, send(client, origin, "POST", "/issue", "").statusCode());
            assertEquals(200, send(client, origin, "GET", "/customer", "").statusCode());
            var denied = send(client, origin, "GET", "/admin", "");
            assertEquals(302, denied.statusCode());
            assertEquals("/unauthorized.html", denied.headers().firstValue("location").orElseThrow());
            assertEquals(302, send(client, origin, "GET", "/customer", "").statusCode());
        });
    }

    private static HttpResponse<String> send(HttpClient client, String origin, String method,
            String path, String body) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(origin + path));
        if ("GET".equals(method)) {
            request.GET();
        } else {
            request.method(method, HttpRequest.BodyPublishers.ofString(body));
        }
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }
}
