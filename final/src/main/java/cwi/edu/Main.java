package cwi.edu;
import io.javalin.Javalin;
import io.javalin.rendering.template.JavalinJte;
import cwi.edu.data.OrderStore;

public class Main {
    public static void main(String[] args) {
        createApp(new UsersController()).start(7070);
    }

    static Javalin createApp(UsersController usersController) {
        return createApp(usersController, new OrdersController(new OrderStore()));
    }

    static Javalin createApp(UsersController usersController, OrdersController ordersController) {
        AuthController authController = new AuthController(usersController);
        return Javalin.create(config -> {
            config.fileRenderer(new JavalinJte());
            config.staticFiles.add("/public");
            config.routes.beforeMatched(AuthController::authorize);
            config.routes.get("/", ctx -> ctx.redirect("/index.html"));
            config.routes.post("/register", usersController::create);
            config.routes.post("/account", authController::login);
            config.routes.post("/logout", authController::logout);
            config.routes.get("/account", ctx -> ctx.render("jte/account.jte"),
                AppRole.CUSTOMER, AppRole.ADMIN);
            config.routes.get("/orders", ordersController::getOrders,
                AppRole.CUSTOMER, AppRole.ADMIN);
            config.routes.post("/orders", ordersController::createOrder,
                AppRole.CUSTOMER, AppRole.ADMIN);
            config.routes.get("/orders/{id}", ordersController::getOrder,
                AppRole.CUSTOMER, AppRole.ADMIN);
            config.routes.post("/orders/{id}/items", ordersController::createOrderItem,
                AppRole.CUSTOMER, AppRole.ADMIN);
            config.routes.delete("/orders/items/{id}", ordersController::deleteOrderItem,
                AppRole.CUSTOMER, AppRole.ADMIN);
            config.routes.post("/orders/items/{id}/delete", ordersController::deleteOrderItem,
                AppRole.CUSTOMER, AppRole.ADMIN);
        });
    }
}