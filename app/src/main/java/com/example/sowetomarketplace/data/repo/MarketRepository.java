package com.example.sowetomarketplace.data.repo;

import android.content.Context;
import com.example.sowetomarketplace.data.remote.*;
import com.google.gson.JsonObject;
import java.util.function.Consumer;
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
    private final Context context;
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
        this.context = context.getApplicationContext();
        productDao = AppDatabase.getDatabase(context).productDao();
        catalog = Transformations.map(productDao.getAllProducts(), entities -> {
            List<Product> products = new ArrayList<>();
            if (entities != null) for (ProductEntity entity : entities) products.add(entity.toDomain());
            products.sort((a, b) -> Boolean.compare(b.isOpenNow(), a.isOpenNow()));
            return products;
        });
    }
    public LiveData<List<Product>> feed() {
        RemoteSync.refresh();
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
        return Transformations.map(feed(), products -> {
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
        RemoteSync.refresh();
        return Transformations.map(productDao.sellerProductsByAccount(accountId), entities -> {
            List<Product> products = new ArrayList<>();
            if (entities != null) for (ProductEntity entity : entities) products.add(entity.toDomain());
            return products;
        });
    }
    public LiveData<Product> product(String id) {
        return Transformations.map(productDao.observeById(id), entity -> entity == null ? null : entity.toDomain());
    }
    public void productById(String id, Consumer<Product> callback) {
        final OperationIdentity actor=OperationIdentity.capture();
        AppDatabase.databaseWriteExecutor.execute(() -> {
            ProductEntity entity=null;
            try {
                actor.requireCurrent();entity=productDao.byId(id);
                if(actor.shared){entity=RemoteApi.GSON.fromJson(actor.api().request("GET","/products/"+RemoteApi.segment(id),null),ProductEntity.class);actor.requireCurrent();RemoteSync.resolveImage(entity);productDao.insert(entity);}
            }catch(RuntimeException failure){entity=null;}
            Product value=entity==null?null:entity.toDomain();
            new Handler(Looper.getMainLooper()).post(()->{try{actor.requireCurrent();callback.accept(value);}catch(RuntimeException changed){callback.accept(null);}});
        });
    }
    public void deleteOwnedProduct(String id, String owner, Consumer<RepositoryResult<Boolean>> callback) {
        final OperationIdentity actor=OperationIdentity.capture();
        AppDatabase.databaseWriteExecutor.execute(() -> {
            RepositoryResult<Boolean> result;
            try {
                actor.requireActor(owner,com.example.sowetomarketplace.data.model.UserSession.UserRole.SELLER);
                ProductEntity existing = productDao.byId(id);
                if (existing == null || owner == null || !owner.equals(existing.sellerAccountId)) result = RepositoryResult.failure(RepositoryResult.Code.ROLE_MISMATCH, "This listing belongs to another vendor");
                else { if (actor.shared) {actor.api().request("DELETE", "/products/" + RemoteApi.segment(id), null);actor.requireCurrent();} productDao.deleteOwned(id, owner); result = RepositoryResult.success(true); }
            } catch (RuntimeException failure) { result = RemoteSync.failure(failure); }
            RepositoryResult<Boolean> answer = result; new Handler(Looper.getMainLooper()).post(() -> callback.accept(answer));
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
    public void saveOwnedProduct(Product product, String sellerAccountId, Consumer<RepositoryResult<Product>> callback) {
        Long expectedRevision = product != null && product.updatedAt > 0 ? product.updatedAt : null;
        saveOwnedProduct(product, sellerAccountId, expectedRevision, callback);
    }

    public void saveOwnedProduct(Product product, String sellerAccountId, Long expectedRevision,
                                 Consumer<RepositoryResult<Product>> callback) {
        if (product == null || sellerAccountId == null || sellerAccountId.isEmpty()) {
            callback.accept(RepositoryResult.failure(RepositoryResult.Code.VALIDATION, "A signed-in vendor is required"));
            return;
        }
        OperationIdentity actor = OperationIdentity.capture();
        AppDatabase database = AppDatabase.getDatabase(context);
        AppDatabase.databaseWriteExecutor.execute(() -> {
            RepositoryResult<Product> result;
            try {
                actor.requireActor(sellerAccountId, com.example.sowetomarketplace.data.model.UserSession.UserRole.SELLER);
                ProductEntity listing = ProductEntity.fromDomain(product);
                listing.sellerAccountId = sellerAccountId;
                result = actor.shared
                        ? saveSharedListing(listing, expectedRevision, actor)
                        : database.runInTransaction(() -> saveLocalListing(listing, expectedRevision));
            } catch (RuntimeException failure) {
                result = RemoteSync.failure(failure);
            }
            RepositoryResult<Product> answer = result;
            new Handler(Looper.getMainLooper()).post(() -> callback.accept(answer));
        });
    }

    private RepositoryResult<Product> saveLocalListing(ProductEntity listing, Long expectedRevision) {
        ProductEntity current = productDao.byId(listing.id);
        if (current == null && expectedRevision != null) {
            return RepositoryResult.failure(RepositoryResult.Code.UNAVAILABLE_ITEM, "This listing is no longer available");
        }
        if (current != null) {
            if (!listing.sellerAccountId.equals(current.sellerAccountId)) {
                return RepositoryResult.failure(RepositoryResult.Code.ROLE_MISMATCH, "This listing does not belong to your vendor account");
            }
            long reviewedRevision = expectedRevision == null ? listing.updatedAt : expectedRevision;
            if (reviewedRevision != current.updatedAt) return listingConflict();
        }
        listing.updatedAt = current == null ? System.currentTimeMillis()
                : Math.max(System.currentTimeMillis(), current.updatedAt + 1);
        productDao.insert(listing);
        return RepositoryResult.success(listing.toDomain());
    }

    private RepositoryResult<Product> saveSharedListing(ProductEntity listing, Long expectedRevision, OperationIdentity actor) {
        ProductEntity current = productDao.byId(listing.id);
        if (current != null && !listing.sellerAccountId.equals(current.sellerAccountId)) {
            return RepositoryResult.failure(RepositoryResult.Code.ROLE_MISMATCH, "This listing does not belong to your vendor account");
        }
        boolean editing = expectedRevision != null || current != null;
        actor.requireCurrent();
        listing.imageUrl = RemoteSync.uploadImage(listing.imageUrl, actor);
        JsonObject body = RemoteApi.GSON.toJsonTree(listing).getAsJsonObject();
        if (editing) body.addProperty("expectedUpdatedAt", expectedRevision == null ? listing.updatedAt : expectedRevision);
        try {
            actor.requireCurrent();
            ProductEntity saved = RemoteApi.GSON.fromJson(actor.api().request(
                    editing ? "PUT" : "POST", editing ? "/products/" + RemoteApi.segment(listing.id) : "/products", body),
                    ProductEntity.class);
            actor.requireCurrent();
            RemoteSync.resolveImage(saved);
            productDao.insert(saved);
            return RepositoryResult.success(saved.toDomain());
        } catch (RemoteApi.Failure failure) {
            if (editing && failure.status == 409) return listingConflict();
            throw failure;
        }
    }

    private static <T> RepositoryResult<T> listingConflict() {
        return RepositoryResult.failure(RepositoryResult.Code.LISTING_CONFLICT,
                "This listing changed. Reload it and review the current stock before saving.");
    }

    public void updateOwnedStock(String id, String sellerAccountId, long expectedRevision, int stock,
                                 Consumer<RepositoryResult<Integer>> callback) {
        if (stock < 0) { callback.accept(RepositoryResult.failure(RepositoryResult.Code.VALIDATION, "Stock cannot be negative")); return; }
        productById(id, product -> {
            if (product == null || sellerAccountId == null || !sellerAccountId.equals(product.sellerAccountId)) { callback.accept(RepositoryResult.failure(RepositoryResult.Code.ROLE_MISMATCH, "Listing ownership could not be verified")); return; }
            if (product.updatedAt != expectedRevision) { callback.accept(listingConflict()); return; }
            product.stockQuantity = stock;
            product.listingStatus = product.isDraft ? "DRAFT" : stock == 0 ? "PAUSED" : stock <= 2 ? "LOW_STOCK" : "LIVE";
            saveOwnedProduct(product, sellerAccountId, expectedRevision, result -> callback.accept(result.isSuccess()
                    ? RepositoryResult.success(stock) : RepositoryResult.failure(result.code, result.message)));
        });
    }

    public LiveData<List<Product>> searchNaturalLanguage(String query) {
        MutableLiveData<MarketConnectAiService.SearchQuery> parsedQuery = new MutableLiveData<>();
        LiveData<List<Product>> results = Transformations.switchMap(parsedQuery, parsed ->
            Transformations.map(catalog, products -> {
                List<Product> matches = new ArrayList<>();
                for (Product product : products) {
                    if (product.isDraft || product.stockQuantity <= 0 || !("LIVE".equals(product.listingStatus) || "LOW_STOCK".equals(product.listingStatus))) continue;
                    double amount = parsed.quantity == null ? 1d : parsed.quantity.doubleValue();
                    if (amount <= 0 || amount > product.stockQuantity) continue;
                    if (parsed.unit != null && !parsed.unit.name().equalsIgnoreCase(product.priceUnit)) continue;
                    if (parsed.minPrice != null && product.price * amount < parsed.minPrice.doubleValue()) continue;
                    if (parsed.maxPrice != null && product.price * amount > parsed.maxPrice.doubleValue()) continue;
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
                parsedQuery.setValue(new MarketConnectAiService.SearchQuery(query, Collections.singletonList("__unparsed_query__"),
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
