package com.example.sowetomarketplace.data.local;

import androidx.annotation.NonNull;
import androidx.room.Entity;

@Entity(tableName = "favorites", primaryKeys = {"accountId", "productId"})
public class FavoriteEntity {
    @NonNull public String accountId;
    @NonNull public String productId;
    public long createdAt;

    public FavoriteEntity(@NonNull String accountId, @NonNull String productId, long createdAt) {
        this.accountId = accountId;
        this.productId = productId;
        this.createdAt = createdAt;
    }
}
