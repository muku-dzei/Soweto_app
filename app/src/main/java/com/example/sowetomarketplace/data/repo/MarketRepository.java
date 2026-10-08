package com.example.sowetomarketplace.data.repo;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.sowetomarketplace.data.model.Product;

import java.util.ArrayList;
import java.util.List;

public class MarketRepository {

    private static MarketRepository INSTANCE;
    public static MarketRepository get() {
        if (INSTANCE == null) INSTANCE = new MarketRepository();
        return INSTANCE;
    }

    private MarketRepository() {}

    public LiveData<List<Product>> feed() {
        MutableLiveData<List<Product>> live = new MutableLiveData<>();
        live.setValue(sampleFeed());
        return live;
    }

    public LiveData<List<Product>> discover() {
        MutableLiveData<List<Product>> live = new MutableLiveData<>();
        live.setValue(sampleDiscover());
        return live;
    }

    // Replace with Retrofit: @GET("/api/products/feed")
    private List<Product> sampleFeed() {
        List<Product> list = new ArrayList<>();
        list.add(new Product("p1", "Handcrafted Zambezi Bowl",
                "Locally carved from Mukwa wood. Food-safe finish.",
                "Home & Decor", 240.00, "ZMW",
                "https://images.unsplash.com/photo-1610701596007-11502861dcfa?w=1200",
                "Chikondi Woodworks", null, 128, 14, true));
        list.add(new Product("p2", "Chitenge Tote Bag",
                "Bright chitenge fabric, leather trim, hand-stitched in Lusaka.",
                "Fashion", 180.00, "ZMW",
                "https://images.unsplash.com/photo-1591561954557-26941169b49e?w=1200",
                "Mwaba Studio", null, 342, 27, true));
        list.add(new Product("p3", "Roasted Zambian Coffee Beans",
                "Single-origin from Mbala, medium roast, 500g.",
                "Food", 95.00, "ZMW",
                "https://images.unsplash.com/photo-1447933601403-0c6688de566e?w=1200",
                "Mbala Roasters", null, 76, 5, true));
        list.add(new Product("p4", "Woven Grass Basket",
                "Traditional Tonga basket, natural dyes, one-of-a-kind.",
                "Home & Decor", 310.00, "ZMW",
                "https://images.unsplash.com/photo-1595079676339-1534801ad6cf?w=1200",
                "Southern Weavers", null, 210, 19, false));
        return list;
    }

    private List<Product> sampleDiscover() {
        // Reuse feed and let the staggered layout vary heights
        List<Product> list = new ArrayList<>(sampleFeed());
        list.addAll(sampleFeed());
        return list;
    }
}