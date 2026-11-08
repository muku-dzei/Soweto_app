package com.example.sowetomarketplace.data.local;

import androidx.lifecycle.LiveData;
import androidx.room.*;
import java.util.List;

@Dao public interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY name COLLATE NOCASE") LiveData<List<CategoryEntity>> all();
    @Query("SELECT * FROM categories ORDER BY name COLLATE NOCASE") List<CategoryEntity> allSync();
    @Query("SELECT * FROM categories WHERE name = :name COLLATE NOCASE LIMIT 1") CategoryEntity byName(String name);
    @Insert(onConflict = OnConflictStrategy.REPLACE) void upsert(CategoryEntity category);
    @Query("DELETE FROM categories WHERE categoryId = :id") int delete(String id);
    @Query("DELETE FROM categories") void clearAll();
}
