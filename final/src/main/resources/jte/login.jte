<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Final Project</title>
    <link rel="stylesheet" href="/styles.css">
</head>
<body>
    <main class="login-panel">
        <h1>OrderMart</h1>
        <h3>Login Here</h3>
        <form class="login-form" action="/account" method="POST">
            <label for="username">Username</label>
            <input type="text" id="username" name="username" autocomplete="username" required>

            <label for="password">Password</label>
            <input type="password" id="password" name="password" autocomplete="current-password" required>

            <button type="submit">Log In</button>
        </form>
        <p>Need an account? <a href="/index.html">Register</a></p>
    </main>
</body>
</html>