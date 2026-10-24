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

    private final List<Product> inMemoryFeed = new ArrayList<>();
    private final MutableLiveData<List<Product>> feedLiveData = new MutableLiveData<>();

    private MarketRepository() {
        inMemoryFeed.addAll(sampleFeed());
        feedLiveData.setValue(new ArrayList<>(inMemoryFeed));
    }

    public LiveData<List<Product>> feed() {
        return feedLiveData;
    }

    public void addProduct(Product product) {
        if (product != null) {
            inMemoryFeed.add(0, product);
            feedLiveData.setValue(new ArrayList<>(inMemoryFeed));
        }
    }

    public LiveData<List<Product>> discover() {
        MutableLiveData<List<Product>> live = new MutableLiveData<>();
        live.setValue(sampleDiscover());
        return live;
    }

    /**
     * Executes FR4 Natural Language Search powered by MarketConnectAiService.
     */
    public LiveData<List<Product>> searchNaturalLanguage(String query) {
        MutableLiveData<List<Product>> live = new MutableLiveData<>();
        com.example.sowetomarketplace.data.ai.MarketConnectAiService.getInstance()
                .service()
                .parseSearchAsync(query, new com.example.sowetomarketplace.data.ai.MarketConnectAiService.AiCallback<>() {
                    @Override
                    public void onSuccess(com.example.sowetomarketplace.data.ai.MarketConnectAiService.SearchQuery parsed) {
                        List<Product> all = sampleDiscover();
                        List<Product> filtered = new ArrayList<>();
                        for (Product p : all) {
                            boolean match = true;
                            if (parsed.maxPrice != null && p.price > parsed.maxPrice.doubleValue()) {
                                match = false;
                            }
                            if (parsed.minPrice != null && p.price < parsed.minPrice.doubleValue()) {
                                match = false;
                            }
                            if (parsed.category != com.example.sowetomarketplace.data.ai.MarketConnectAiService.ProductCategory.UNKNOWN) {
                                if (p.category == null || !p.category.toLowerCase().contains(parsed.category.label().toLowerCase())) {
                                    match = false;
                                }
                            }
                            if (match) filtered.add(p);
                        }
                        live.setValue(filtered);
                    }

                    @Override
                    public void onError(com.example.sowetomarketplace.data.ai.MarketConnectAiService.AIError error) {
                        live.setValue(sampleFeed());
                    }
                });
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