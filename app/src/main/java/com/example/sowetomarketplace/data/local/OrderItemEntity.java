package com.example.sowetomarketplace.data.local;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "order_items")
public class OrderItemEntity {
    @PrimaryKey @NonNull public String orderItemId;
    @NonNull public String orderId;
    @NonNull public String productId;
    public String vendorAccountId;
    @NonNull public String titleSnapshot;
    public long unitPriceMinor;
    public int quantity;
    @NonNull public String vendorStatus;

    public OrderItemEntity(@NonNull String orderItemId, @NonNull String orderId,
                           @NonNull String productId, String vendorAccountId,
                           @NonNull String titleSnapshot, long unitPriceMinor,
                           int quantity, @NonNull String vendorStatus) {
        this.orderItemId = orderItemId;
        this.orderId = orderId;
        this.productId = productId;
        this.vendorAccountId = vendorAccountId;
        this.titleSnapshot = titleSnapshot;
        this.unitPriceMinor = unitPriceMinor;
        this.quantity = quantity;
        this.vendorStatus = vendorStatus;
    }
}
