package com.example.sowetomarketplace.data.local;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.ColumnInfo;
import androidx.room.PrimaryKey;

import com.example.sowetomarketplace.data.model.Product;

@Entity(tableName = "products")
public class ProductEntity {

    @PrimaryKey
    @NonNull
    public String id;

    public String title;
    public String description;
    public String category;
    public double price;
    public String currency;
    public String imageUrl;
    public String sellerName;
    public String sellerAvatarUrl;
    public int likes;
    public int comments;
    public boolean aiTagged;

    public ProductEntity() {
        this.id = "";
    }

    @ColumnInfo(defaultValue = "8")
    public int openingHour = 8;
    @ColumnInfo(defaultValue = "17")
    public int closingHour = 17;

    @Ignore
    public ProductEntity(@NonNull String id, String title, String description, String category,
                         double price, String currency, String imageUrl,
                         String sellerName, String sellerAvatarUrl,
                         int likes, int comments, boolean aiTagged) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.category = category;
        this.price = price;
        this.currency = currency;
        this.imageUrl = imageUrl;
        this.sellerName = sellerName;
        this.sellerAvatarUrl = sellerAvatarUrl;
        this.likes = likes;
        this.comments = comments;
        this.aiTagged = aiTagged;
    }

    public static ProductEntity fromDomain(Product product) {
        ProductEntity entity = new ProductEntity(
                product.id,
                product.title,
                product.description,
                product.category,
                product.price,
                product.currency,
                product.imageUrl,
                product.sellerName,
                product.sellerAvatarUrl,
                product.likes,
                product.comments,
                product.aiTagged
        );
        entity.openingHour = product.openingHour;
        entity.closingHour = product.closingHour;
        return entity;
    }

    public Product toDomain() {
        return new Product(
                id,
                title,
                description,
                category,
                price,
                currency,
                imageUrl,
                sellerName,
                sellerAvatarUrl,
                likes,
                comments,
                aiTagged, openingHour, closingHour
        );
    }
}
