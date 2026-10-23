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
        // Sort time-oriented: open sellers first
        Collections.sort(list, (p1, p2) -> Boolean.compare(p2.isOpenNow(), p1.isOpenNow()));
        live.setValue(list);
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
                "Home & Decor", 240.00, "ZMW",
                "https://images.unsplash.com/photo-1610701596007-11502861dcfa?w=1200",
                "Chikondi Woodworks", null, 128, 14, true, 8, 18));

        list.add(new Product("p2", "Chitenge Tote Bag",
                "Bright chitenge fabric, leather trim, hand-stitched in Lusaka.",
                "Fashion", 180.00, "ZMW",
                "https://images.unsplash.com/photo-1591561954557-26941169b49e?w=1200",
                "Mwaba Studio", null, 342, 27, true, 9, 17));

        list.add(new Product("p3", "Roasted Zambian Coffee Beans",
                "Single-origin from Mbala, medium roast, 500g.",
                "Food", 95.00, "ZMW",
                "https://images.unsplash.com/photo-1447933601403-0c6688de566e?w=1200",
                "Mbala Roasters", null, 76, 5, true, 6, 15));

        list.add(new Product("p4", "Woven Grass Basket",
                "Traditional Tonga basket, natural dyes, one-of-a-kind.",
                "Home & Decor", 310.00, "ZMW",
                "https://images.unsplash.com/photo-1595079676339-1534801ad6cf?w=1200",
                "Southern Weavers", null, 210, 19, false, 8, 16));

        return list;
    }

    private List<Product> sampleDiscover() {
        List<Product> list = new ArrayList<>(sampleFeed());
        list.addAll(sampleFeed());
        return list;
    }
}
