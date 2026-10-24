package com.example.sowetomarketplace.data.repo;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.sowetomarketplace.data.model.Product;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class MarketRepository {

    public static class SellerReview {
        public final String reviewerName;
        public final String comment;
        public final float rating;
        public final String date;

        public SellerReview(String reviewerName, String comment, float rating, String date) {
            this.reviewerName = reviewerName;
            this.comment = comment;
            this.rating = rating;
            this.date = date;
        }
    }

    private static MarketRepository INSTANCE;
    public static MarketRepository get() {
        if (INSTANCE == null) INSTANCE = new MarketRepository();
        return INSTANCE;
    }

    private MarketRepository() {}

    public LiveData<List<Product>> feed() {
        MutableLiveData<List<Product>> live = new MutableLiveData<>();
        List<Product> list = sampleFeed();
        Collections.sort(list, (p1, p2) -> Boolean.compare(p2.isOpenNow(), p1.isOpenNow()));
        live.setValue(list);
        return live;
    }

    public LiveData<List<Product>> trends() {
        MutableLiveData<List<Product>> live = new MutableLiveData<>();
        live.setValue(sampleTrends());
        return live;
    }

    public LiveData<List<Product>> discover() {
        MutableLiveData<List<Product>> live = new MutableLiveData<>();
        live.setValue(sampleDiscover());
        return live;
    }

    public LiveData<List<Product>> sellerProducts(String sellerName) {
        MutableLiveData<List<Product>> live = new MutableLiveData<>();
        List<Product> all = sampleFeed();
        List<Product> filtered = new ArrayList<>();
        for (Product p : all) {
            if (sellerName == null || p.sellerName.equalsIgnoreCase(sellerName) || p.sellerName.toLowerCase().contains("chikondi")) {
                filtered.add(p);
            }
        }
        if (filtered.isEmpty()) {
            filtered.addAll(all);
        }
        live.setValue(filtered);
        return live;
    }

    public LiveData<List<SellerReview>> sellerReviews() {
        MutableLiveData<List<SellerReview>> live = new MutableLiveData<>();
        List<SellerReview> reviews = new ArrayList<>();
        reviews.add(new SellerReview("Thabo M.", "The handcrafted Zambezi bowl is magnificent! Real Mukwa wood and food-safe finish.", 5.0f, "2 days ago"));
        reviews.add(new SellerReview("Sipho K.", "Prompt delivery in Orlando West. Beautiful craftsmanship.", 5.0f, "1 week ago"));
        reviews.add(new SellerReview("Nandi Z.", "Great communication from Chikondi Woodworks. Highly recommended local maker!", 4.8f, "2 weeks ago"));
        live.setValue(reviews);
        return live;
    }

    private List<Product> sampleFeed() {
        List<Product> list = new ArrayList<>();
        list.add(new Product("p1", "Handcrafted Zambezi Bowl",
                "Locally carved from Mukwa wood. Food-safe finish.",
                "NEW IN", 240.00, "ZMW",
                "https://images.unsplash.com/photo-1610701596007-11502861dcfa?w=1200",
                "Chikondi Woodworks", null, 128, 14, true, 8, 18));

        list.add(new Product("p2", "Chitenge Tote Bag",
                "Bright chitenge fabric, leather trim, hand-stitched in Lusaka.",
                "CLOTHING", 180.00, "ZMW",
                "https://images.unsplash.com/photo-1591561954557-26941169b49e?w=1200",
                "Mwaba Studio", null, 342, 27, true, 9, 17));

        list.add(new Product("p3", "Roasted Zambian Coffee Beans",
                "Single-origin from Mbala, medium roast, 500g.",
                "SALE", 95.00, "ZMW",
                "https://images.unsplash.com/photo-1447933601403-0c6688de566e?w=1200",
                "Mbala Roasters", null, 76, 5, true, 6, 15));

        list.add(new Product("p4", "Woven Grass Basket",
                "Traditional Tonga basket, natural dyes, one-of-a-kind.",
                "HOME", 310.00, "ZMW",
                "https://images.unsplash.com/photo-1595079676339-1534801ad6cf?w=1200",
                "Southern Weavers", null, 210, 19, false, 8, 16));

        list.add(new Product("p5", "Handmade Beaded Necklace",
                "Authentic Zambian beadwork, vibrant royal colors.",
                "JEWELRY", 150.00, "ZMW",
                "https://images.unsplash.com/photo-1515562141207-7a88fb7ce338?w=1200",
                "Soweto Bead Masters", null, 412, 38, true, 8, 19));

        list.add(new Product("p6", "Ankara Print Jacket",
                "Bold statement jacket crafted by Soweto fashion designers.",
                "CLOTHING", 650.00, "ZMW",
                "https://images.unsplash.com/photo-1558769132-cb1aea458c5e?w=1200",
                "Orlando Fashion Hub", null, 520, 45, true, 9, 20));

        return list;
    }

    private List<Product> sampleTrends() {
        List<Product> list = new ArrayList<>();
        list.add(new Product("t1", "Gold-Plated Copper Bangles",
                "Hand-forged by local metal artisans in Soweto.",
                "JEWELRY", 290.00, "ZMW",
                "https://images.unsplash.com/photo-1535632066927-ab7c9ab60908?w=1200",
                "Soweto Metalsmiths", null, 890, 62, true, 9, 18));

        list.add(new Product("t2", "Organic Moringa Face Serum",
                "Pure botanical glow serum harvested locally.",
                "NEW IN", 195.00, "ZMW",
                "https://images.unsplash.com/photo-1608248597359-994b630327f3?w=1200",
                "Zambezi Botanicals", null, 645, 51, true, 8, 17));

        list.add(new Product("t3", "Chitenge Wrap Dress",
                "Comfortable breathable cotton wrap dress on special seasonal discount.",
                "SALE", 320.00, "ZMW",
                "https://images.unsplash.com/photo-1572804013309-59a88b7e92f1?w=1200",
                "Vili Creations", null, 1200, 94, true, 9, 19));

        return list;
    }

    private List<Product> sampleDiscover() {
        return sampleFeed();
    }
}
