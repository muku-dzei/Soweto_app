package com.example.sowetomarketplace.data.local;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "demo_orders")
public class DemoOrderEntity {
    @PrimaryKey @NonNull public String orderId;
    public String customerEmail;
    public String deliveryMethod;
    public String sellerNotes;
    public double total;
    public int itemCount;
    public long createdAt;

    public DemoOrderEntity(@NonNull String orderId, String customerEmail, String deliveryMethod,
                           String sellerNotes, double total, int itemCount, long createdAt) {
        this.orderId = orderId;
        this.customerEmail = customerEmail;
        this.deliveryMethod = deliveryMethod;
        this.sellerNotes = sellerNotes;
        this.total = total;
        this.itemCount = itemCount;
        this.createdAt = createdAt;
    }
}
