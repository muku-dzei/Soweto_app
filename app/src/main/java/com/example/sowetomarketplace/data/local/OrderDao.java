package com.example.sowetomarketplace.data.local;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface OrderDao {
    @Query("SELECT * FROM demo_orders WHERE customerEmail = :email ORDER BY createdAt DESC")
    LiveData<List<DemoOrderEntity>> orders(String email);
    @Query("SELECT * FROM demo_orders WHERE customerEmail = :email ORDER BY createdAt DESC")
    List<DemoOrderEntity> ordersSync(String email);
    @Insert(onConflict = OnConflictStrategy.REPLACE) void insert(DemoOrderEntity order);
}
