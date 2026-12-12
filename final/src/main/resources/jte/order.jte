@import java.util.List
@import cwi.edu.data.Order
@import cwi.edu.data.OrderItem
@param Order order
@param List<OrderItem> items
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Order ${order.getUserOrderNumber()} - OrderMart</title>
    <link rel="stylesheet" href="/styles.css">
</head>
<body>
<main class="panel">
    <h1>Order ${order.getUserOrderNumber()}</h1>
    <a href="/orders">Back to orders</a>
    <p>Total: ${order.getTotalAmount().toPlainString()}</p>
    @if(items.isEmpty())
        <p>This order has no items.</p>
    @else
        <div class="table-wrapper"><table>
            <thead><tr><th>Item</th><th>Description</th><th>Price</th><th>Quantity</th><th>Total</th><th>Action</th></tr></thead>
            <tbody>
            @for(OrderItem item : items)
                <tr>
                    <td>${item.getItemName()}</td>
                    <td>${item.getItemDescription()}</td>
                    <td>${item.getItemPrice().toPlainString()}</td>
                    <td>${item.getQuantity()}</td>
                    <td>${item.getTotal().toPlainString()}</td>
                    <td>
                        <form action="/orders/items/${item.getOrderItemId()}/delete" method="POST">
                            <button type="submit">Delete item</button>
                        </form>
                    </td>
                </tr>
            @endfor
            </tbody>
        </table></div>
    @endif
    <h2>Add item</h2>
    <form class="login-form" action="/orders/${order.getOrderId()}/items" method="POST">
        <label for="itemName">Item name</label>
        <input id="itemName" name="itemName" maxlength="255" required>
        <label for="itemDescription">Description</label>
        <textarea id="itemDescription" name="itemDescription"></textarea>
        <label for="itemPrice">Price</label>
        <input id="itemPrice" name="itemPrice" type="number" min="0" max="9999999999999.99" step="0.01" required>
        <label for="quantity">Quantity</label>
        <input id="quantity" name="quantity" type="number" min="1" max="2147483647" value="1" required>
        <button type="submit">Add item</button>
    </form>
</main>
</body>
</html>
