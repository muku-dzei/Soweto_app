package com.example.sowetomarketplace.data.local;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.ColumnInfo;
import androidx.room.PrimaryKey;

import com.example.sowetomarketplace.data.model.DemoProductPhotos;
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
    @ColumnInfo(defaultValue = "'piece'") public String priceUnit = "piece";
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
    @ColumnInfo(defaultValue = "10") public int stockQuantity = 10;
    @ColumnInfo(defaultValue = "'LIVE'") public String listingStatus = "LIVE";
    @ColumnInfo(defaultValue = "1") public boolean pickupEnabled = true;
    @ColumnInfo(defaultValue = "1") public boolean deliveryEnabled = true;
    @ColumnInfo(defaultValue = "0") public boolean isDraft = false;
    @ColumnInfo(defaultValue = "'Soweto'") public String sellerLocation = "Soweto";
    @ColumnInfo(defaultValue = "4.8") public float rating = 4.8f;
    public String sellerAccountId;
    @ColumnInfo(defaultValue = "0") public long updatedAt;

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
        entity.stockQuantity = product.stockQuantity;
        entity.listingStatus = product.listingStatus;
        entity.pickupEnabled = product.pickupEnabled;
        entity.deliveryEnabled = product.deliveryEnabled;
        entity.isDraft = product.isDraft;
        entity.sellerLocation = product.sellerLocation;
        entity.rating = product.rating;
        entity.sellerAccountId = product.sellerAccountId;
        entity.updatedAt = product.updatedAt;
        entity.priceUnit = product.priceUnit;
        return entity;
    }

    public Product toDomain() {
        Product product = new Product(
                id,
                title,
                description,
                category,
                price,
                currency,
                DemoProductPhotos.resolve(id, sellerAccountId, imageUrl),
                sellerName,
                sellerAvatarUrl,
                likes,
                comments,
                aiTagged, openingHour, closingHour
        );
        product.stockQuantity = stockQuantity;
        product.listingStatus = listingStatus;
        product.pickupEnabled = pickupEnabled;
        product.deliveryEnabled = deliveryEnabled;
        product.isDraft = isDraft;
        product.sellerLocation = sellerLocation;
        product.rating = rating;
        product.sellerAccountId = sellerAccountId;
        product.updatedAt = updatedAt;
        product.priceUnit = priceUnit;
        return product;
    }
}
