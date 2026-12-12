package cwi.edu;

import cwi.edu.data.User;
import io.javalin.http.Context;
import io.javalin.http.UnauthorizedResponse;

public class AuthController {
    private final UsersController users;

    public AuthController(UsersController users) {
        this.users = users;
    }

    public void login(Context ctx) {
        User user = users.authenticateUser(ctx.formParam("username"), ctx.formParam("password"));
        if (user == null) {
            clear(ctx);
            throw new UnauthorizedResponse("Invalid username or password");
        }
        start(ctx, user);
        ctx.redirect("/account");
    }

    static void start(Context ctx, User user) {
        clear(ctx);
        ctx.cookieStore().set("user-id", Integer.toString(user.getUserId()));
        ctx.cookieStore().set("user-role", user.getRole());
    }

    public void logout(Context ctx) {
        clear(ctx);
        ctx.redirect("/login.html");
    }

    private static void clear(Context ctx) {
        ctx.cookieStore().clear();
        ctx.removeCookie("user-auth", "/");
    }

    static void authorize(Context ctx) {
        if (ctx.routeRoles().isEmpty()) {
            return;
        }
        Object id = ctx.cookieStore().get("user-id");
        Object role = ctx.cookieStore().get("user-role");
        if (!(id instanceof String) || !(role instanceof String)) {
            deny(ctx);
            return;
        }
        try {
            int userId = Integer.parseInt((String) id);
            AppRole userRole = AppRole.valueOf((String) role);
            if (userId > 0 && ctx.routeRoles().contains(userRole)) {
                ctx.attribute("user-id", userId);
                return;
            }
        } catch (IllegalArgumentException e) {
            deny(ctx);
            return;
        }
        deny(ctx);
    }

    private static void deny(Context ctx) {
        clear(ctx);
        ctx.redirect("/unauthorized.html");
        ctx.skipRemainingHandlers();
    }
}
