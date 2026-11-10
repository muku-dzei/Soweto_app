package com.example.sowetomarketplace.data.local;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface OrderDao {
    @Query("SELECT * FROM demo_orders WHERE customerAccountId = :accountId ORDER BY createdAt DESC")
    LiveData<List<DemoOrderEntity>> orders(String accountId);
    @Query("SELECT * FROM demo_orders WHERE customerAccountId = :accountId ORDER BY createdAt DESC")
    List<DemoOrderEntity> ordersSync(String accountId);
    @Insert(onConflict = OnConflictStrategy.REPLACE) void insert(DemoOrderEntity order);
    @Insert(onConflict = OnConflictStrategy.ABORT) void insertItems(List<OrderItemEntity> items);
    @Query("SELECT * FROM order_items WHERE orderId = :orderId") List<OrderItemEntity> itemsSync(String orderId);
    @Query("SELECT * FROM order_items WHERE vendorAccountId = :vendorAccountId ORDER BY orderId") LiveData<List<OrderItemEntity>> vendorItems(String vendorAccountId);
    @Query("UPDATE order_items SET vendorStatus = :status WHERE orderItemId = :orderItemId AND vendorAccountId = :vendorAccountId")
    int updateVendorStatus(String vendorAccountId, String orderItemId, String status);
    @Query("UPDATE order_items SET vendorStatus = :status WHERE orderItemId = :itemId AND vendorAccountId IS NULL")
    int updateDemoStatus(String itemId, String status);
    @Query("SELECT * FROM order_items WHERE vendorAccountId = :accountId ORDER BY orderId") List<OrderItemEntity> vendorItemsSync(String accountId);
    @Query("SELECT * FROM order_items") List<OrderItemEntity> allItemsSync();
    @Query("SELECT order_items.* FROM order_items INNER JOIN demo_orders ON order_items.orderId = demo_orders.orderId WHERE demo_orders.customerAccountId = :accountId ORDER BY demo_orders.createdAt DESC")
    LiveData<List<OrderItemEntity>> customerItems(String accountId);
    @Query("SELECT * FROM order_items") LiveData<List<OrderItemEntity>> items();
    @Query("UPDATE demo_orders SET status = :status WHERE orderId = :id") int updateOrderStatus(String id, String status);
    @Query("SELECT * FROM order_items WHERE orderItemId = :id LIMIT 1") OrderItemEntity itemById(String id);
    @Query("SELECT order_items.* FROM order_items INNER JOIN demo_orders ON order_items.orderId = demo_orders.orderId WHERE order_items.orderItemId = :id AND demo_orders.customerAccountId = :customerAccountId AND order_items.vendorStatus = 'COMPLETED' LIMIT 1")
    OrderItemEntity completedCustomerItem(String id, String customerAccountId);
    @Query("SELECT DISTINCT demo_orders.* FROM demo_orders INNER JOIN order_items ON demo_orders.orderId = order_items.orderId WHERE order_items.vendorAccountId = :accountId ORDER BY demo_orders.createdAt DESC")
    List<DemoOrderEntity> ordersForVendorSync(String accountId);
    @Query("SELECT * FROM demo_orders WHERE orderId = :orderId LIMIT 1") DemoOrderEntity orderById(String orderId);
    @Insert(onConflict = OnConflictStrategy.REPLACE) void upsertItems(List<OrderItemEntity> items);
    @Query("DELETE FROM order_items") void clearItems();
    @Query("DELETE FROM demo_orders") void clearOrders();
    @androidx.room.Transaction default void clearAll() { clearItems(); clearOrders(); }
}
