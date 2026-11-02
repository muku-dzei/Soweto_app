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
}
