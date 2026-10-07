package com.example.sowetomarketplace.data.model;

import java.util.Locale;

public class Product {
    public final String id;
    public final String title;
    public final String description;
    public final String category;
    public final double price;
    public final String currency;      // "ZMW"
    public final String imageUrl;
    public final String sellerName;
    public final String sellerAvatarUrl;
    public final int likes;
    public final int comments;
    public final boolean aiTagged;
    public int aspectRatioHeight = 0;  // used only by the Pinterest grid

    public Product(String id, String title, String description, String category,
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

    public String formattedPrice() {
        String curr = (currency != null && !currency.trim().isEmpty()) ? currency.trim() + " " : "";
        return curr + String.format(Locale.getDefault(), "%,.2f", price);
    }
}
