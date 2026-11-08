package com.example.sowetomarketplace.data.repo;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import com.example.sowetomarketplace.data.local.*;
import com.example.sowetomarketplace.data.model.UserSession;
import com.example.sowetomarketplace.data.remote.*;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/** Reviews are derived from a completed purchase, never from a caller-provided product or customer. */
public class ReviewRepository {
    private static ReviewRepository INSTANCE;
    protected final AppDatabase database;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final MutableLiveData<String> status = new MutableLiveData<>("");
    public LiveData<String> status() { return status; }
    public ReviewRepository(AppDatabase database) { this.database = database; }
    public static synchronized ReviewRepository get(Context context) {
        if (INSTANCE == null) INSTANCE = new ReviewRepository(AppDatabase.getDatabase(context));
        return INSTANCE;
    }
    public static synchronized void resetForTests() { INSTANCE = null; }
    public LiveData<List<ReviewEntity>> reviews(String productId) {
        if (RemoteConfig.enabled()) {
            String origin = RemoteConfig.baseUrl(), token = RemoteConfig.token();
            if (Looper.myLooper() == Looper.getMainLooper()) status.setValue("Loading shared reviews…");
            else status.postValue("Loading shared reviews…");
            AppDatabase.databaseWriteExecutor.execute(() -> {
                try {
                    List<ReviewEntity> reviews = RemoteSync.list(new RemoteApi(origin, token).request(
                            "GET", "/reviews?productId=" + RemoteApi.segment(productId), null), ReviewEntity.class);
                    RemoteSync.ensureCurrent(origin, token);
                    database.runInTransaction(() -> { for (ReviewEntity review : reviews) database.reviewDao().upsert(review); });
                    status.postValue("");
                } catch (RuntimeException failure) { status.postValue(failure.getMessage()); }
            });
        }
        return database.reviewDao().byProduct(productId);
    }

    public void submit(String orderItemId, int rating, String comment,
                       Consumer<RepositoryResult<ReviewEntity>> callback) {
        String actorId = UserSession.get().getAccountId();
        String clean = comment == null ? "" : comment.trim();
        if (rating < 1 || rating > 5 || clean.length() > 2000) {
            callback.accept(RepositoryResult.failure(RepositoryResult.Code.VALIDATION, "Choose 1–5 stars and a comment of at most 2,000 characters"));
            return;
        }
        if (RemoteConfig.enabled()) { submitRemote(orderItemId, rating, clean, actorId, callback); return; }
        AppDatabase.databaseWriteExecutor.execute(() -> {
            AtomicReference<RepositoryResult<ReviewEntity>> result = new AtomicReference<>();
            try {
                database.runInTransaction(() -> {
                    UserSession session = UserSession.get();
                    AccountEntity customer = database.accountDao().byId(actorId);
                    if (!session.isAuthenticated() || !session.isCustomer() || !actorId.equals(session.getAccountId())
                            || customer == null || !"CUSTOMER".equals(customer.role)) {
                        result.set(RepositoryResult.failure(RepositoryResult.Code.ROLE_MISMATCH, "Sign in with the customer account that placed this order"));
                        return;
                    }
                    OrderItemEntity item = database.orderDao().completedCustomerItem(orderItemId, actorId);
                    if (item == null) {
                        result.set(RepositoryResult.failure(RepositoryResult.Code.VALIDATION, "Only your completed purchases can be reviewed"));
                        return;
                    }
                    if (database.reviewDao().byCustomerProduct(actorId, item.productId) != null) {
                        result.set(RepositoryResult.failure(RepositoryResult.Code.VALIDATION, "You have already reviewed this product"));
                        return;
                    }
                    ReviewEntity review = new ReviewEntity(UUID.randomUUID().toString(), item.orderItemId,
                            item.productId, item.vendorAccountId, actorId, customer.displayName, rating, clean, System.currentTimeMillis());
                    database.reviewDao().insert(review);
                    result.set(RepositoryResult.success(review));
                });
            } catch (RuntimeException failure) {
                result.set(RepositoryResult.failure(RepositoryResult.Code.DATABASE_FAILURE, "Unable to save review"));
            }
            callback.accept(result.get());
        });
    }
    private void submitRemote(String itemId, int rating, String comment, String actor,
                              Consumer<RepositoryResult<ReviewEntity>> callback) {
        String origin = RemoteConfig.baseUrl(), token = RemoteConfig.token();
        UserSession user = UserSession.get();
        if (!user.isAuthenticated() || !user.isCustomer() || token.isEmpty()) {
            deliver(callback, RepositoryResult.failure(RepositoryResult.Code.ROLE_MISMATCH, "Sign in with the customer account that placed this order"));
            return;
        }
        AppDatabase.databaseWriteExecutor.execute(() -> {
            try {
                ensureCustomer(origin, token, actor);
                JsonObject body = new JsonObject(); body.addProperty("orderItemId", itemId);
                body.addProperty("rating", rating); body.addProperty("comment", comment);
                ReviewEntity review = RemoteApi.GSON.fromJson(new RemoteApi(origin, token).request("POST", "/reviews", body), ReviewEntity.class);
                ensureCustomer(origin, token, actor);
                database.reviewDao().upsert(review);
                status.postValue(""); deliver(callback, RepositoryResult.success(review));
            } catch (RuntimeException failure) {
                status.postValue(failure.getMessage()); deliver(callback, RemoteSync.failure(failure));
            }
        });
    }
    private void ensureCustomer(String origin, String token, String actor) {
        RemoteSync.ensureCurrent(origin, token);
        UserSession user = UserSession.get();
        if (!user.isAuthenticated() || !user.isCustomer() || !actor.equals(user.getAccountId()))
            throw new RemoteApi.Failure(401, "Customer account changed. Open the order again.");
    }
    private <T> void deliver(Consumer<RepositoryResult<T>> callback, RepositoryResult<T> result) {
        if (Looper.myLooper() == Looper.getMainLooper()) callback.accept(result);
        else main.post(() -> callback.accept(result));
    }

}
