Javalin web server for online orders.

Standalone registration, login, and login-failed pages are served from
`final/src/main/resources/public` at `/index.html`, `/login.html`, and
`/unauthorized.html`. JTE navigation uses standard `<a href="...">` links
to these pages. `/` redirects to the static registration page. Invalid
registrations return an HTML error with a link back to the registration form.

Authentication uses Javalin's CookieStore, like the bank example, to store the
user ID and role. No HTTP sessions are used. Invalid credentials and logout
clear the cookie.
Failed logins return a styled error page with a link back to login.

**Security warning:** CookieStore values are not signed. A user can alter the
user ID or role, bypassing role and ownership checks. This implementation is
for the course example and must not be used with real accounts or data.

All account/order routes require CUSTOMER or ADMIN through `beforeMatched`.
Both roles can manage only their own orders; unauthorized requests redirect to
`/unauthorized.html`. Order list and detail pages use JTE.

The application uses your existing `online_orders` MySQL database with
`users`, `orders`, and `order_items` tables. It does not create or change the
schema automatically. The JDBC URL and database login
settings are in [`MyBatisConfig`](final/src/main/java/cwi/edu/data/MyBatisConfig.java),
not environment variables or environment files. Do not commit real credentials.

Order routes:
- `GET /orders`: list your orders.
- `POST /orders`: create an empty order, then add items.
- `GET /orders/{id}`: view an order and its item form.
- `POST /orders/{id}/items`: add an item using `itemName`, `itemDescription`,
  `itemPrice`, and `quantity`.
- `DELETE /orders/items/{id}`: delete an item.
- `POST /orders/items/{id}/delete`: HTML-form equivalent of item deletion.

Prices use decimal arithmetic, quantities must be positive integers, and
item totals and order totals are calculated on the server. Item changes and
order-total updates are committed together.
Displayed order numbers start at 1 for each user, ordered by database order ID;
URLs retain globally unique IDs. If an order is deleted directly from the
database, later displayed numbers will shift.

Run tests: `mvn -f final/pom.xml test`. Tests use lightweight fixtures to check
HTTP flows, validation, cookie authentication, and JTE output without connecting
to a database. MySQL persistence must be verified against your existing tables.
