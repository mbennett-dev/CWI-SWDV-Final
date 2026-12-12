package cwi.edu.data;

import java.util.List;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface OrderItemMapper {
    @Select("SELECT * FROM order_items WHERE order_id = #{orderId} ORDER BY created_at, order_item_id")
    List<OrderItem> getOrderItems(int orderId);

    @Select("SELECT i.* FROM order_items i JOIN orders o ON o.order_id = i.order_id "
        + "WHERE i.order_item_id = #{id} AND o.user_id = #{userId}")
    OrderItem getOwnedItem(@Param("id") int id, @Param("userId") int userId);

    @Insert("INSERT INTO order_items (order_id, item_name, item_description, item_price, quantity, total) "
        + "VALUES (#{orderId}, #{itemName}, #{itemDescription}, #{itemPrice}, #{quantity}, #{total})")
    @Options(useGeneratedKeys = true, keyProperty = "orderItemId")
    int insert(OrderItem item);

    @Delete("DELETE FROM order_items WHERE order_item_id = #{id} AND order_id = #{orderId}")
    int delete(@Param("id") int id, @Param("orderId") int orderId);
}
