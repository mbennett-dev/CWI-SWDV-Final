@import java.util.List
@import cwi.edu.data.Order
@param List<Order> orders
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Orders - OrderMart</title>
    <link rel="stylesheet" href="/styles.css">
</head>
<body>
<main class="panel">
    <h1>Orders</h1>
    <a href="/account">Back to account</a>
    <form action="/orders" method="POST">
        <button type="submit">Create order</button>
    </form>
    @if(orders.isEmpty())
        <p>You have no orders yet.</p>
    @else
        <div class="table-wrapper"><table>
            <thead><tr><th>Order</th><th>Date</th><th>Total</th></tr></thead>
            <tbody>
            @for(Order order : orders)
                <tr>
                    <td><a href="/orders/${order.getOrderId()}">Order ${order.getUserOrderNumber()}</a></td>
                    <td>${order.getOrderDate().toString()}</td>
                    <td>${order.getTotalAmount().toPlainString()}</td>
                </tr>
            @endfor
            </tbody>
        </table></div>
    @endif
</main>
</body>
</html>
