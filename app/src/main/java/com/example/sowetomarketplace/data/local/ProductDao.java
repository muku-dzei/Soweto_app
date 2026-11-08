package com.example.sowetomarketplace.data.local;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface ProductDao {

    @Query("SELECT * FROM products")
    LiveData<List<ProductEntity>> getAllProducts();

    @Query("SELECT * FROM products")
    List<ProductEntity> getAllProductsSync();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertAll(List<ProductEntity> products);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(ProductEntity product);

    @Query("SELECT COUNT(*) FROM products")
    int getCount();

    @Query("SELECT * FROM products WHERE sellerName = :seller AND listingStatus = :status")
    LiveData<List<ProductEntity>> sellerProductsByStatus(String seller, String status);

    @Query("UPDATE products SET listingStatus = :status, isDraft = :isDraft WHERE id = :id")
    void updateListingStatus(String id, String status, boolean isDraft);

    @Query("SELECT * FROM products WHERE id = :id LIMIT 1") ProductEntity byId(String id);
    @Query("SELECT * FROM products WHERE sellerAccountId = :sellerAccountId ORDER BY updatedAt DESC") LiveData<List<ProductEntity>> sellerProductsByAccount(String sellerAccountId);
    @Query("UPDATE products SET stockQuantity = :stock, listingStatus = :status, updatedAt = :updatedAt WHERE id = :id AND sellerAccountId = :sellerAccountId")
    int updateOwnedStock(String id, String sellerAccountId, int stock, String status, long updatedAt);
    @Query("SELECT * FROM products WHERE id = :id LIMIT 1") LiveData<ProductEntity> observeById(String id);
    @Query("DELETE FROM products WHERE id = :id AND sellerAccountId = :owner") int deleteOwned(String id, String owner);
    @Query("DELETE FROM products") void clearAll();
}
