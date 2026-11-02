package com.example.sowetomarketplace.data.local;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import java.util.List;

@Dao
public interface CartDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE) void save(PersistedCartEntity item);
    @Query("SELECT * FROM persisted_cart WHERE accountId = :accountId ORDER BY updatedAt") LiveData<List<PersistedCartEntity>> items(String accountId);
    @Query("SELECT * FROM persisted_cart WHERE accountId = :accountId ORDER BY updatedAt") List<PersistedCartEntity> itemsSync(String accountId);
    @Query("DELETE FROM persisted_cart WHERE accountId = :accountId AND productId = :productId") void remove(String accountId, String productId);
    @Query("DELETE FROM persisted_cart WHERE accountId = :accountId") void clear(String accountId);
}
