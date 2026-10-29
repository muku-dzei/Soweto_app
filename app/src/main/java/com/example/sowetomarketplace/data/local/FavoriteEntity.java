package com.example.sowetomarketplace.data.local;

import androidx.annotation.NonNull;
import androidx.room.Entity;

@Entity(tableName = "favorites", primaryKeys = {"userEmail", "productId"})
public class FavoriteEntity {
    @NonNull public String userEmail;
    @NonNull public String productId;
    public long createdAt;

    public FavoriteEntity(@NonNull String userEmail, @NonNull String productId, long createdAt) {
        this.userEmail = userEmail;
        this.productId = productId;
        this.createdAt = createdAt;
    }
}
