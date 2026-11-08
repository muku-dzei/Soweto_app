package com.example.sowetomarketplace.data.local;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "reviews", indices = {@Index(value = {"customerAccountId", "productId"}, unique = true)})
public class ReviewEntity {
    @PrimaryKey @NonNull public String reviewId;
    @NonNull public String orderItemId;
    @NonNull public String productId;
    public String vendorAccountId;
    @NonNull public String customerAccountId;
    public String reviewerName;
    public int rating;
    public String comment;
    public long createdAt;

    public ReviewEntity(@NonNull String reviewId, @NonNull String orderItemId, @NonNull String productId,
                        String vendorAccountId, @NonNull String customerAccountId, String reviewerName,
                        int rating, String comment, long createdAt) {
        this.reviewId = reviewId; this.orderItemId = orderItemId; this.productId = productId;
        this.vendorAccountId = vendorAccountId; this.customerAccountId = customerAccountId;
        this.reviewerName = reviewerName; this.rating = rating; this.comment = comment; this.createdAt = createdAt;
    }
}
