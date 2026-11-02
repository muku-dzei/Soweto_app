package com.example.sowetomarketplace.data.local;

import androidx.annotation.NonNull;
import androidx.room.Entity;

@Entity(tableName = "persisted_cart", primaryKeys = {"accountId", "productId"})
public class PersistedCartEntity {
    @NonNull public String accountId;
    @NonNull public String productId;
    public int quantity;
    public long updatedAt;

    public PersistedCartEntity(@NonNull String accountId, @NonNull String productId, int quantity, long updatedAt) {
        this.accountId = accountId;
        this.productId = productId;
        this.quantity = quantity;
        this.updatedAt = updatedAt;
    }
}
