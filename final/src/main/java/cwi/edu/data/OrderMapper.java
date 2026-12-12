package cwi.edu.data;

import java.util.List;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

public interface OrderMapper {
    String SELECT_NUMBERED_ORDER = "SELECT o.*, (SELECT COUNT(*) FROM orders previous "
        + "WHERE previous.user_id = o.user_id AND previous.order_id <= o.order_id) AS user_order_number "
        + "FROM orders o ";

    @Select(SELECT_NUMBERED_ORDER
        + "WHERE o.user_id = #{userId} ORDER BY o.order_date DESC, o.order_id DESC")
    List<Order> getUserOrders(int userId);

    @Select(SELECT_NUMBERED_ORDER + "WHERE o.order_id = #{id} AND o.user_id = #{userId}")
    Order getOrder(@Param("id") int id, @Param("userId") int userId);

    @Select("SELECT * FROM orders WHERE order_id = #{id} AND user_id = #{userId} FOR UPDATE")
    Order lockOrder(@Param("id") int id, @Param("userId") int userId);

    @Insert("INSERT INTO orders (user_id) VALUES (#{userId})")
    @Options(useGeneratedKeys = true, keyProperty = "orderId")
    int insert(Order order);

    @Update("UPDATE orders SET total_amount = "
        + "(SELECT COALESCE(SUM(total), 0) FROM order_items WHERE order_id = #{id}) WHERE order_id = #{id}")
    int updateTotal(int id);
}
