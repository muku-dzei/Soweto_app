package com.example.sowetomarketplace.data.local;

import androidx.lifecycle.LiveData;
import androidx.room.*;
import java.util.List;

@Dao public interface ReviewDao {
    @Query("SELECT * FROM reviews WHERE vendorAccountId = :id ORDER BY createdAt DESC") LiveData<List<ReviewEntity>> byVendor(String id);
    @Query("SELECT * FROM reviews WHERE productId = :id ORDER BY createdAt DESC") LiveData<List<ReviewEntity>> byProduct(String id);
    @Query("SELECT * FROM reviews ORDER BY createdAt DESC") List<ReviewEntity> allSync();
    @Query("SELECT * FROM reviews WHERE customerAccountId = :customerId AND productId = :productId LIMIT 1") ReviewEntity byCustomerProduct(String customerId, String productId);
    @Insert(onConflict = OnConflictStrategy.ABORT) void insert(ReviewEntity review);
    @Insert(onConflict = OnConflictStrategy.REPLACE) void upsert(ReviewEntity review);
    @Update void update(ReviewEntity review);
    @Query("DELETE FROM reviews") void clearAll();
}
