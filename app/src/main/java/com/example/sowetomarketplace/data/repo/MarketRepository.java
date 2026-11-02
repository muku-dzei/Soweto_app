package com.example.sowetomarketplace.data.repo;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;
import com.example.sowetomarketplace.data.ai.MarketConnectAiService;
import com.example.sowetomarketplace.data.local.*;
import com.example.sowetomarketplace.data.model.Product;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class MarketRepository {
    public static class SellerReview {
        public final String reviewerName, comment, date;
        public final float rating;
        public SellerReview(String reviewerName, String comment, float rating, String date) {
            this.reviewerName = reviewerName; this.comment = comment;
            this.rating = rating; this.date = date;
        }
    }
    private static MarketRepository INSTANCE;
    private final ProductDao productDao;
    private final LiveData<List<Product>> catalog;

    public static synchronized void init(Context context) {
        if (INSTANCE == null) INSTANCE = new MarketRepository(context.getApplicationContext());
    }
    public static MarketRepository get() {
        if (INSTANCE == null) throw new IllegalStateException("Initialize MarketRepository with application context first");
        return INSTANCE;
    }
    public static synchronized void resetForTests() { INSTANCE = null; }
    private MarketRepository(Context context) {
        productDao = AppDatabase.getDatabase(context).productDao();
        catalog = Transformations.map(productDao.getAllProducts(), entities -> {
            List<Product> products = new ArrayList<>();
            if (entities != null) for (ProductEntity entity : entities) products.add(entity.toDomain());
            products.sort((a, b) -> Boolean.compare(b.isOpenNow(), a.isOpenNow()));
            return products;
        });
    }
    public LiveData<List<Product>> feed() {
        return Transformations.map(catalog, products -> {
            List<Product> visible = new ArrayList<>();
            for (Product product : products) {
                boolean active = "LIVE".equals(product.listingStatus) || "LOW_STOCK".equals(product.listingStatus);
                if (!product.isDraft && active && product.stockQuantity > 0) visible.add(product);
            }
            return visible;
        });
    }
    public LiveData<List<Product>> discover() { return catalog; }
    public LiveData<List<Product>> trends() {
        return Transformations.map(catalog, products -> {
            List<Product> sorted = new ArrayList<>(products);
            sorted.sort((a, b) -> Integer.compare(b.likes, a.likes));
            return new ArrayList<>(sorted.subList(0, Math.min(3, sorted.size())));
        });
    }
    public LiveData<List<Product>> sellerProducts(String sellerName) {
        return Transformations.map(catalog, products -> {
            List<Product> mine = new ArrayList<>();
            for (Product product : products) if (sellerName != null && sellerName.equalsIgnoreCase(product.sellerName)) mine.add(product);
            return mine;
        });
    }
    public LiveData<List<Product>> sellerProductsForAccount(String accountId) {
        return Transformations.map(productDao.sellerProductsByAccount(accountId), entities -> {
            List<Product> products = new ArrayList<>();
            if (entities != null) for (ProductEntity entity : entities) products.add(entity.toDomain());
            return products;
        });
    }
    public LiveData<List<Product>> sellerProductsByStatus(String sellerName, String status) {
        return Transformations.map(productDao.sellerProductsByStatus(sellerName, status), entities -> {
            List<Product> products = new ArrayList<>();
            if (entities != null) for (ProductEntity entity : entities) products.add(entity.toDomain());
            return products;
        });
    }
    public void updateListingStatus(String id, String status, boolean draft) {
        AppDatabase.databaseWriteExecutor.execute(() -> productDao.updateListingStatus(id, status, draft));
    }
    public void addProduct(Product product) { addProduct(product, () -> {}); }
    public void addProduct(Product product, Runnable onSaved) {
        if (product == null) return;
        AppDatabase.databaseWriteExecutor.execute(() -> {
            productDao.insert(ProductEntity.fromDomain(product));
            new Handler(Looper.getMainLooper()).post(onSaved);
        });
    }
    public void saveOwnedProduct(Product product, String sellerAccountId, java.util.function.Consumer<RepositoryResult<Product>> callback) {
        if (product == null || sellerAccountId == null || sellerAccountId.isEmpty()) {
            callback.accept(RepositoryResult.failure(RepositoryResult.Code.VALIDATION, "A signed-in vendor is required")); return;
        }
        AppDatabase.databaseWriteExecutor.execute(() -> {
            ProductEntity existing = productDao.byId(product.id);
            if (existing != null && existing.sellerAccountId == null) {
                new Handler(Looper.getMainLooper()).post(() -> callback.accept(RepositoryResult.failure(RepositoryResult.Code.ROLE_MISMATCH, "Demonstration products are read-only"))); return;
            }
            if (existing != null && !sellerAccountId.equals(existing.sellerAccountId)) {
                new Handler(Looper.getMainLooper()).post(() -> callback.accept(RepositoryResult.failure(RepositoryResult.Code.ROLE_MISMATCH, "This listing belongs to another vendor"))); return;
            }
            product.sellerAccountId = sellerAccountId; product.updatedAt = System.currentTimeMillis();
            productDao.insert(ProductEntity.fromDomain(product));
            new Handler(Looper.getMainLooper()).post(() -> callback.accept(RepositoryResult.success(product)));
        });
    }
    public void updateOwnedStock(String id, String sellerAccountId, int stock, java.util.function.Consumer<RepositoryResult<Integer>> callback) {
        String status = stock <= 0 ? "PAUSED" : stock <= 2 ? "LOW_STOCK" : "LIVE";
        AppDatabase.databaseWriteExecutor.execute(() -> {
            int changed = productDao.updateOwnedStock(id, sellerAccountId, stock, status, System.currentTimeMillis());
            new Handler(Looper.getMainLooper()).post(() -> callback.accept(changed == 1 ? RepositoryResult.success(stock)
                    : RepositoryResult.failure(RepositoryResult.Code.ROLE_MISMATCH, "Listing ownership could not be verified")));
        });
    }
    public LiveData<List<Product>> searchNaturalLanguage(String query) {
        MutableLiveData<MarketConnectAiService.SearchQuery> parsedQuery = new MutableLiveData<>();
        LiveData<List<Product>> results = Transformations.switchMap(parsedQuery, parsed ->
            Transformations.map(catalog, products -> {
                List<Product> matches = new ArrayList<>();
                for (Product product : products) {
                    if (parsed.minPrice != null && product.price < parsed.minPrice.doubleValue()) continue;
                    if (parsed.maxPrice != null && product.price > parsed.maxPrice.doubleValue()) continue;
                    String text = (product.title + " " + product.description + " " + product.category).toLowerCase(Locale.ROOT);
                    MarketConnectAiService.ProductCategory category = MarketConnectAiService.ProductCategory.parse(product.category);
                    if (category == MarketConnectAiService.ProductCategory.UNKNOWN) {
                        MarketConnectAiService.AIResult<MarketConnectAiService.ProductCategorisation> guess =
                            MarketConnectAiService.getInstance().service().categoriseProduct(
                                new MarketConnectAiService.ProductDraft(product.title, product.description, product.category));
                        if (guess instanceof MarketConnectAiService.AIResult.Success) category =
                            ((MarketConnectAiService.AIResult.Success<MarketConnectAiService.ProductCategorisation>) guess).data().category;
                    }
                    if (parsed.category.isKnown() && category != parsed.category) continue;
                    if (!parsed.keywords.isEmpty() && parsed.keywords.stream().noneMatch(k -> text.contains(k.toLowerCase(Locale.ROOT)))) continue;
                    matches.add(product);
                }
                if (parsed.sort == MarketConnectAiService.SortOrder.PRICE_ASC) matches.sort((a,b) -> Double.compare(a.price,b.price));
                if (parsed.sort == MarketConnectAiService.SortOrder.PRICE_DESC) matches.sort((a,b) -> Double.compare(b.price,a.price));
                return matches;
            }));
        MarketConnectAiService.getInstance().service().parseSearchAsync(query, new MarketConnectAiService.AiCallback<>() {
            public void onSuccess(MarketConnectAiService.SearchQuery parsed) { parsedQuery.setValue(parsed); }
            public void onError(MarketConnectAiService.AIError error) {
                parsedQuery.setValue(new MarketConnectAiService.SearchQuery(query, Collections.emptyList(),
                    MarketConnectAiService.ProductCategory.UNKNOWN, null, null, null, "ZMW", null, null, null, null, null));
            }
        });
        return results;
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

}
