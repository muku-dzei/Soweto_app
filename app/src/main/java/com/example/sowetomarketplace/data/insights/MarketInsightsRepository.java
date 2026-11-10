package com.example.sowetomarketplace.data.insights;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import com.example.sowetomarketplace.data.ai.MarketConnectAiService;
import com.example.sowetomarketplace.data.local.AppDatabase;
import com.example.sowetomarketplace.data.local.DemoOrderEntity;
import com.example.sowetomarketplace.data.local.OrderItemEntity;
import com.example.sowetomarketplace.data.local.ProductEntity;
import com.example.sowetomarketplace.data.model.DemoProductPhotos;
import com.example.sowetomarketplace.data.model.UserSession;
import com.example.sowetomarketplace.data.remote.RemoteConfig;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicInteger;

/** Read-only Room projections; connected repositories populate the same cache. */
public final class MarketInsightsRepository {
    private final AppDatabase database;
    private final Executor executor;
    public MarketInsightsRepository(Context context) { this(AppDatabase.getDatabase(context), AppDatabase.databaseWriteExecutor); }
    public MarketInsightsRepository(AppDatabase database, Executor executor) { this.database = database; this.executor = executor; }

    public LiveData<List<String>> categories() {
        MediatorLiveData<List<String>> result = new MediatorLiveData<>();
        Set<String> managed = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        Set<String> listed = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        Runnable publish = () -> {
            Set<String> combined = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
            for (MarketConnectAiService.ProductCategory category : MarketConnectAiService.ProductCategory.values()) if (category.isKnown()) combined.add(category.label());
            combined.addAll(managed); combined.addAll(listed); result.setValue(new ArrayList<>(combined));
        };
        result.addSource(database.categoryDao().all(), values -> {
            managed.clear(); if (values != null) for (com.example.sowetomarketplace.data.local.CategoryEntity category : values) managed.add(categoryName(category.name));
            publish.run();
        });
        result.addSource(database.productDao().getAllProducts(), values -> {
            listed.clear(); if (values != null) for (ProductEntity product : values) if (product.category != null && !product.category.isBlank()) listed.add(categoryName(product.category));
            publish.run();
        });
        return result;
    }

    public LiveData<MarketInsightsEngine.Comparison> comparison(MarketInsightsEngine.Request request) {
        MediatorLiveData<MarketInsightsEngine.Comparison> result = new MediatorLiveData<>();
        AtomicInteger generation = new AtomicInteger();
        boolean shared = RemoteConfig.enabled();
        result.addSource(database.productDao().getAllProducts(), products -> {
            int current = generation.incrementAndGet();
            List<ProductEntity> snapshot = products == null ? new ArrayList<>() : new ArrayList<>(products);
            executor.execute(() -> {
                if (shared) snapshot.removeIf(product -> product.sellerAccountId == null || product.sellerAccountId.isBlank());
                MarketInsightsEngine.Comparison comparison = MarketInsightsEngine.compare(listings(snapshot, null), request, System.currentTimeMillis());
                if (generation.get() == current) result.postValue(comparison);
            });
        });
        return result;
    }

    /** Public live results are restricted to the currently authenticated seller, including async delivery. */
    public LiveData<MarketInsightsEngine.Summary> vendorSummary(String vendorId) {
        MediatorLiveData<MarketInsightsEngine.Summary> result = new MediatorLiveData<>();
        if (!authorizedVendor(vendorId)) { result.setValue(emptySummary()); return result; }
        AtomicInteger generation = new AtomicInteger();
        Handler main = new Handler(Looper.getMainLooper());
        Runnable refresh = () -> {
            int current = generation.incrementAndGet();
            if (!authorizedVendor(vendorId)) { result.setValue(emptySummary()); return; }
            executor.execute(() -> {
                MarketInsightsEngine.Summary summary = authorizedVendor(vendorId) ? vendorSummarySync(vendorId, System.currentTimeMillis()) : emptySummary();
                main.post(() -> {
                    if (generation.get() == current) result.setValue(authorizedVendor(vendorId) ? summary : emptySummary());
                });
            });
        };
        result.addSource(database.productDao().getAllProducts(), ignored -> refresh.run());
        result.addSource(database.orderDao().vendorItems(vendorId), ignored -> refresh.run());
        return result;
    }

    /** Low-level explicit-scope reader for trusted repository composition and deterministic database fixtures. */
    public MarketInsightsEngine.Summary vendorSummarySync(String vendorId, long now) {
        if (vendorId == null || vendorId.isBlank()) return MarketInsightsEngine.summarize(new ArrayList<>(), new ArrayList<>(), now);
        return database.runInTransaction(() -> {
            List<MarketInsightsEngine.Sale> sales = new ArrayList<>();
            for (OrderItemEntity item : database.orderDao().vendorItemsSync(vendorId)) {
                DemoOrderEntity order = database.orderDao().orderById(item.orderId);
                if (order != null) sales.add(new MarketInsightsEngine.Sale(item.productId, item.titleSnapshot,
                        item.quantity, item.unitPriceMinor, order.createdAt, item.vendorStatus));
            }
            return MarketInsightsEngine.summarize(listings(database.productDao().getAllProductsSync(), vendorId), sales, now);
        });
    }

    public static MarketInsightsEngine.Request request(MarketConnectAiService.SearchQuery query, String categoryOverride) {
        String category = categoryOverride == null ? query.category.isKnown() && !query.keywords.contains("or") ? query.category.label() : "" : categoryOverride;
        return new MarketInsightsEngine.Request(query.keywords, category,
                query.unit == null ? null : query.unit.label(), query.quantity,
                minor(query.minPrice), minor(query.maxPrice), query.priceBasis == MarketConnectAiService.PriceBasis.PER_UNIT, query.currency);
    }
    private static Long minor(BigDecimal value) { return value == null ? null : value.multiply(BigDecimal.valueOf(100)).setScale(0, RoundingMode.HALF_UP).longValueExact(); }
    private static List<MarketInsightsEngine.Listing> listings(List<ProductEntity> products, String vendorId) {
        List<MarketInsightsEngine.Listing> result = new ArrayList<>();
        for (ProductEntity product : products) {
            if (vendorId != null && !vendorId.equals(product.sellerAccountId)) continue;
            if (!Double.isFinite(product.price) || product.price <= 0) continue;
            long minor;
            try { minor = BigDecimal.valueOf(product.price).movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact(); }
            catch (ArithmeticException invalid) { continue; }
            result.add(new MarketInsightsEngine.Listing(product.id, product.title, categoryName(product.category), product.sellerName,
                    product.sellerAccountId, product.priceUnit, product.currency, minor, product.stockQuantity,
                    product.listingStatus, product.isDraft, product.updatedAt,
                    DemoProductPhotos.resolve(product.id, product.sellerAccountId, product.imageUrl),
                    product.pickupEnabled, product.deliveryEnabled));
        }
        return result;
    }
    private static String categoryName(String value) {
        MarketConnectAiService.ProductCategory category = MarketConnectAiService.ProductCategory.parse(value);
        return category.isKnown() ? category.label() : value;
    }
    private static boolean authorizedVendor(String vendorId) {
        UserSession session = UserSession.get();
        return session.isAuthenticated() && session.isSeller() && vendorId != null && vendorId.equals(session.getAccountId());
    }
    private static MarketInsightsEngine.Summary emptySummary() { return MarketInsightsEngine.summarize(new ArrayList<>(), new ArrayList<>(), System.currentTimeMillis()); }
}
