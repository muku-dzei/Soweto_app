package com.example.sowetomarketplace.data.local;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface CustomerDao {
    @Query("SELECT * FROM favorites WHERE accountId = :accountId ORDER BY createdAt DESC")
    LiveData<List<FavoriteEntity>> favorites(String accountId);
    @Query("SELECT * FROM favorites WHERE accountId = :accountId AND productId = :productId LIMIT 1")
    FavoriteEntity favorite(String accountId, String productId);
    @Insert(onConflict = OnConflictStrategy.REPLACE) void saveFavorite(FavoriteEntity favorite);
    @Delete void deleteFavorite(FavoriteEntity favorite);
    @Query("SELECT * FROM addresses WHERE accountId = :accountId LIMIT 1")
    LiveData<AddressEntity> address(String accountId);
    @Query("SELECT * FROM addresses WHERE accountId = :accountId LIMIT 1")
    AddressEntity addressSync(String accountId);
    @Insert(onConflict = OnConflictStrategy.REPLACE) void saveAddress(AddressEntity address);
}
