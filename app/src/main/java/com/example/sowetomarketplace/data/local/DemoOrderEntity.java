package com.example.sowetomarketplace.data.local;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

@Entity(tableName = "demo_orders")
public class DemoOrderEntity {
    @PrimaryKey @NonNull public String orderId;
    @NonNull public String customerAccountId;
    public String fulfillmentMethod;
    public String deliveryAddress;
    public String sellerNotes;
    public String paymentMethod;
    public long subtotalMinor;
    public long deliveryFeeMinor;
    public long totalMinor;
    public int itemCount;
    public long createdAt;
    @NonNull public String status;

    public DemoOrderEntity(@NonNull String orderId, @NonNull String customerAccountId,
                           String fulfillmentMethod, String deliveryAddress, String sellerNotes,
                           String paymentMethod, long subtotalMinor, long deliveryFeeMinor,
                           long totalMinor, int itemCount, long createdAt, @NonNull String status) {
        this.orderId = orderId; this.customerAccountId = customerAccountId;
        this.fulfillmentMethod = fulfillmentMethod; this.deliveryAddress = deliveryAddress;
        this.sellerNotes = sellerNotes; this.paymentMethod = paymentMethod;
        this.subtotalMinor = subtotalMinor; this.deliveryFeeMinor = deliveryFeeMinor;
        this.totalMinor = totalMinor; this.itemCount = itemCount;
        this.createdAt = createdAt; this.status = status;
    }

    @Ignore
    public DemoOrderEntity(@NonNull String orderId, String customerAccountId, String fulfillmentMethod,
                           String sellerNotes, double total, int itemCount, long createdAt) {
        this(orderId, customerAccountId, fulfillmentMethod, null, sellerNotes, "SIMULATED",
                Math.round(total * 100), 0, Math.round(total * 100), itemCount, createdAt, "PLACED");
    }
}
