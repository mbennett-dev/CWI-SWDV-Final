@param String error = null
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
<h3>Register Here</h3>

<form id="register-form" action="/register" method="POST">
    <label for="username">Username</label>
    <input type="text" id="username" name="username" maxlength="50" autocomplete="username" required>

    <label for="email">Email</label>
    <input type="email" id="email" name="email" maxlength="255" autocomplete="email" required>

    <label for="firstName">First name</label>
    <input type="text" id="firstName" name="firstName" maxlength="100" autocomplete="given-name" required>

    <label for="lastName">Last name</label>
    <input type="text" id="lastName" name="lastName" maxlength="100" autocomplete="family-name" required>

    <label for="password">Password</label>
    <input type="password" id="password" name="password" autocomplete="new-password" required>

    <button type="submit">Register</button>
    @if(error != null)
        <p id="register-error" role="alert">${error}</p>
    @endif
</form>

<p>Already registered? <a href="/login.html">Log in</a></p>
    </main>
</body>
</html>