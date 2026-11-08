package com.example.sowetomarketplace.data.model;

import java.util.Calendar;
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
    public final int openingHour;      // e.g. 8 (8 AM)
    public final int closingHour;      // e.g. 17 (5 PM)
    public int aspectRatioHeight = 0;  // used only by the Pinterest grid
    public int stockQuantity = 10;
    public String listingStatus = "LIVE";
    public boolean pickupEnabled = true;
    public boolean deliveryEnabled = true;
    public boolean isDraft = false;
    public String sellerLocation = "Soweto";
    public float rating = 4.8f;
    public String sellerAccountId;
    public long updatedAt;
    public String priceUnit = "piece";

    public Product(String id, String title, String description, String category,
                   double price, String currency, String imageUrl,
                   String sellerName, String sellerAvatarUrl,
                   int likes, int comments, boolean aiTagged,
                   int openingHour, int closingHour) {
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
        this.openingHour = openingHour;
        this.closingHour = closingHour;
    }

    public Product(String id, String title, String description, String category,
                   double price, String currency, String imageUrl,
                   String sellerName, String sellerAvatarUrl,
                   int likes, int comments, boolean aiTagged) {
        this(id, title, description, category, price, currency, imageUrl,
             sellerName, sellerAvatarUrl, likes, comments, aiTagged, 8, 17);
    }

    public String formattedPrice() {
        String curr = (currency != null && !currency.trim().isEmpty()) ? currency.trim() + " " : "";
        return curr + String.format(Locale.getDefault(), "%,.2f", price);
    }

    public boolean isOpenNow() {
        int currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        return currentHour >= openingHour && currentHour < closingHour;
    }

    public String operatingHoursText() {
        if (isOpenNow()) {
            return String.format(Locale.getDefault(), "🟢 Open Now • until %02d:00", closingHour);
        } else {
            return String.format(Locale.getDefault(), "🌙 Closed • Opens at %02d:00", openingHour);
        }
    }
}
