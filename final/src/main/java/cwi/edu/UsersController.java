package cwi.edu;

import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.Map;
import java.util.function.Supplier;

import org.apache.ibatis.exceptions.PersistenceException;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.mindrot.jbcrypt.BCrypt;

import cwi.edu.data.MyBatisConfig;
import cwi.edu.data.User;
import cwi.edu.data.UserMapper;
import io.javalin.apibuilder.CrudHandler;
import io.javalin.http.Context;

public class UsersController implements CrudHandler {
    private final Supplier<SqlSessionFactory> factory;

    public UsersController() {
        this(MyBatisConfig::getSqlSessionFactory);
    }

    UsersController(Supplier<SqlSessionFactory> factory) {
        this.factory = factory;
    }

    @Override
    public void getAll(Context ctx) {
        try (SqlSession session = factory.get().openSession()) {
            UserMapper mapper = session.getMapper(UserMapper.class);
            ctx.json(mapper.getAllUsers());
        }
    }

    @Override
    public void getOne(Context ctx, String resourceId) {
        try (SqlSession session = factory.get().openSession()) {
            UserMapper mapper = session.getMapper(UserMapper.class);
            ctx.json(mapper.getById(Integer.parseInt(resourceId)));
        }
    }

    @Override
    public void create(Context ctx) {
        String contentType = ctx.contentType();
        String mediaType = contentType == null ? "" : contentType.split(";", 2)[0].trim();
        boolean form = mediaType.equalsIgnoreCase("application/x-www-form-urlencoded");
        User user;
        if (form) {
            user = new User();
            user.setUsername(ctx.formParam("username"));
            user.setEmail(ctx.formParam("email"));
            user.setFirstName(ctx.formParam("firstName"));
            user.setLastName(ctx.formParam("lastName"));
            user.setPassword(ctx.formParam("password"));
        } else if (mediaType.equalsIgnoreCase("application/json")) {
            user = ctx.bodyAsClass(User.class);
        } else {
            ctx.status(415).json(Map.of("error", "Expected a form or JSON registration"));
            return;
        }
        if (isInvalid(user.getUsername(), 50) || isInvalid(user.getEmail(), 255)
                || isInvalid(user.getFirstName(), 100) || isInvalid(user.getLastName(), 100)) {
            registrationError(ctx, form, 400,
                "Username, email, first name and last name are required and must fit their field limits");
            return;
        }
        if (user.getPassword() == null || user.getPassword().isBlank()
                || user.getPassword().getBytes(StandardCharsets.UTF_8).length > 72) {
            registrationError(ctx, form, 400, "Password is required and must be at most 72 UTF-8 bytes");
            return;
        }
        user.setUserId(0);
        user.setRole("CUSTOMER");
        user.setPassword(BCrypt.hashpw(user.getPassword(), BCrypt.gensalt()));

        try {
            saveUser(user);
        } catch (PersistenceException e) {
            for (Throwable cause = e; cause != null; cause = cause.getCause()) {
                if (cause instanceof SQLException && ((SQLException) cause).getErrorCode() == 1062) {
                    registrationError(ctx, form, 409, "Username or email is already registered");
                    return;
                }
            }
            throw e;
        }

        AuthController.start(ctx, user);
        ctx.redirect(form ? "/account" : "/orders");
    }

    void saveUser(User user) {
        try (SqlSession session = factory.get().openSession()) {
            if (session.getMapper(UserMapper.class).insert(user) != 1 || user.getUserId() <= 0) {
                throw new IllegalStateException("User insert failed");
            }
            session.commit();
        }
    }

    private static void registrationError(Context ctx, boolean form, int status, String error) {
        ctx.status(status);
        if (form) {
            ctx.contentType("text/html").result("<!DOCTYPE html><html lang=\"en\"><head>"
                + "<meta charset=\"UTF-8\"><meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">"
                + "<title>Registration failed</title><link rel=\"stylesheet\" href=\"/styles.css\"></head>"
                + "<body><main class=\"login-panel login-failed\">"
                + "<p role=\"alert\">" + error + "</p>"
                + "<a href=\"/index.html\">Return to registration</a></main></body></html>");
        } else {
            ctx.json(Map.of("error", error));
        }
    }

    private static boolean isInvalid(String value, int maxLength) {
        return value == null || value.isBlank() || value.length() > maxLength;
    }

    public User authenticateUser(String username, String password) {
        if (username == null || username.isBlank() || password == null || password.isBlank()
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            return null;
        }

        User user = findByUsername(username);
        if (user == null || user.getPassword() == null) {
            return null;
        }

        return BCrypt.checkpw(password, user.getPassword()) ? user : null;
    }

    User findByUsername(String username) {
        try (SqlSession session = factory.get().openSession()) {
            return session.getMapper(UserMapper.class).findByUsername(username);
        }
    }

    @Override
    public void update(Context ctx, String resourceId) {
        User user = ctx.bodyAsClass(User.class);
        if (user.getPassword() == null || user.getPassword().isBlank()) {
            ctx.status(400).json(Map.of("error", "Password is required"));
            return;
        }

        user.setUserId(Integer.parseInt(resourceId));
        user.setPassword(BCrypt.hashpw(user.getPassword(), BCrypt.gensalt()));

        try (SqlSession session = factory.get().openSession()) {
            UserMapper mapper = session.getMapper(UserMapper.class);
            if (mapper.update(user) != 1) {
                ctx.status(404).json(Map.of("error", "User not found"));
                return;
            }
            session.commit();
            ctx.json(Map.of("userId", user.getUserId(), "updated", true));
        }
    }

    @Override
    public void delete(Context ctx, String resourceId) {
        try (SqlSession session = factory.get().openSession()) {
            UserMapper mapper = session.getMapper(UserMapper.class);
            mapper.delete(Integer.parseInt(resourceId));
            session.commit();
            ctx.json(Map.of("id", resourceId, "deleted", true));
        }
    }
}