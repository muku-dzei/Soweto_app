package com.example.sowetomarketplace.data.repo;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.MediatorLiveData;
import com.example.sowetomarketplace.data.local.AppDatabase;
import com.example.sowetomarketplace.data.local.DemoOrderEntity;
import com.example.sowetomarketplace.data.local.OrderItemEntity;
import com.example.sowetomarketplace.data.model.UserSession;
import com.example.sowetomarketplace.data.remote.*;
import com.google.gson.JsonObject;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.BooleanSupplier;

/** Role-scoped order reads and atomic vendor progress updates. */
public class OrderRepository {
    public static final class VendorFulfillment {
        public final String method, address, notes;
        private VendorFulfillment(DemoOrderEntity order) {
            method=order.fulfillmentMethod; address=order.deliveryAddress; notes=order.sellerNotes;
        }
    }
    private final AppDatabase database;
    private final Handler main = new Handler(Looper.getMainLooper());

    public static OrderRepository get(Context context) {
        return new OrderRepository(AppDatabase.getDatabase(context.getApplicationContext()));
    }
    public OrderRepository(AppDatabase database) { this.database = database; }

    public LiveData<List<OrderItemEntity>> customerItems(String accountId) {
        if (!isCustomer(accountId)) return empty();
        return scoped(database.orderDao().customerItems(accountId), () -> isCustomer(accountId));
    }
    public LiveData<List<DemoOrderEntity>> customerOrders(String accountId) {
        if (!isCustomer(accountId)) return empty();
        return scoped(database.orderDao().orders(accountId), () -> isCustomer(accountId));
    }
    public LiveData<List<OrderItemEntity>> vendorItems(String accountId) {
        if (!isVendor(accountId)) return empty();
        return scoped(database.orderDao().vendorItems(accountId), () -> isVendor(accountId));
    }

    /** Refresh shared data explicitly; Room observes local changes without a network request. */
    public void refresh() { if (RemoteConfig.enabled()) RemoteSync.refresh(); }

    /** Returns only fulfillment fields after checking this vendor owns an item in the order. */
    public void vendorFulfillment(String orderId, Consumer<VendorFulfillment> callback) {
        String vendorId=UserSession.get().getAccountId();
        if(orderId==null || !isVendor(vendorId)){callback.accept(null);return;}
        AppDatabase.databaseWriteExecutor.execute(() -> {
            VendorFulfillment result=null;
            try {
              if(isVendor(vendorId)) {
                for(OrderItemEntity item:database.orderDao().vendorItemsSync(vendorId)) {
                    if(orderId.equals(item.orderId)) {
                        DemoOrderEntity order=database.orderDao().orderById(orderId);
                        if(order!=null)result=new VendorFulfillment(order);
                        break;
                    }
                }
              }
            } catch(RuntimeException unavailable) { result=null; }
            VendorFulfillment value=result;
            main.post(() -> callback.accept(isVendor(vendorId)?value:null));
        });
    }

    public void advanceItem(String itemId, Consumer<RepositoryResult<Boolean>> callback) {
        UserSession session = UserSession.get();
        String vendorId = session.getAccountId();
        if (!isVendor(vendorId)) {
            deliver(callback, RepositoryResult.failure(RepositoryResult.Code.ROLE_MISMATCH,
                    "A signed-in vendor is required to update orders"));
            return;
        }
        if (RemoteConfig.enabled()) { advanceRemote(itemId, vendorId, callback); return; }
        advanceLocal(itemId, vendorId, false, callback);
    }

    public void advanceDemoItem(String itemId, Consumer<RepositoryResult<Boolean>> callback) {
        String customerId = UserSession.get().getAccountId();
        if (RemoteConfig.enabled() || !isCustomer(customerId)) {
            deliver(callback, RepositoryResult.failure(RepositoryResult.Code.ROLE_MISMATCH,
                    "Demo tracking is available to the customer in Local Demo"));
            return;
        }
        advanceLocal(itemId, customerId, true, callback);
    }

    private void advanceLocal(String itemId, String accountId, boolean demo,
                              Consumer<RepositoryResult<Boolean>> callback) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            try {
                RepositoryResult<Boolean> result = database.runInTransaction(() -> {
                    if (RemoteConfig.enabled() || !(demo ? isCustomer(accountId) : isVendor(accountId))) {
                        return RepositoryResult.failure(RepositoryResult.Code.ROLE_MISMATCH,
                                "Your account or market changed. Open your orders again.");
                    }
                    OrderItemEntity item = database.orderDao().itemById(itemId);
                    if (item == null || !(demo ? ownsDemoItem(accountId, item) : accountId.equals(item.vendorAccountId))) {
                        return RepositoryResult.failure(RepositoryResult.Code.ROLE_MISMATCH,
                                "This order item is unavailable to your account");
                    }
                    String next = nextStatus(item.vendorStatus);
                    if (next == null) {
                        return RepositoryResult.failure(RepositoryResult.Code.VALIDATION,
                                "This order item cannot advance further");
                    }
                    int updated = demo ? database.orderDao().updateDemoStatus(itemId, next)
                            : database.orderDao().updateVendorStatus(accountId, itemId, next);
                    if (updated != 1) {
                        return RepositoryResult.failure(RepositoryResult.Code.ROLE_MISMATCH,
                                "Order ownership could not be verified");
                    }
                    String status = "COMPLETED";
                    for (OrderItemEntity child : database.orderDao().itemsSync(item.orderId)) {
                        if (statusRank(child.vendorStatus) < statusRank(status)) status = child.vendorStatus;
                    }
                    database.orderDao().updateOrderStatus(item.orderId, status);
                    return RepositoryResult.success(true);
                });
                deliver(callback, result);
            } catch (RuntimeException error) {
                deliver(callback, RepositoryResult.failure(RepositoryResult.Code.DATABASE_FAILURE,
                        "Unable to update the order. Try again."));
            }
        });
    }

    private boolean ownsDemoItem(String customerId, OrderItemEntity item) {
        if (item.vendorAccountId != null) return false;
        DemoOrderEntity order = database.orderDao().orderById(item.orderId);
        return order != null && customerId.equals(order.customerAccountId);
    }

    private void advanceRemote(String itemId, String vendorId, Consumer<RepositoryResult<Boolean>> callback) {
        String origin = RemoteConfig.baseUrl(), token = RemoteConfig.token();
        if (token.isEmpty()) {
            deliver(callback, RepositoryResult.failure(RepositoryResult.Code.INVALID_CREDENTIALS, "Sign in to the shared market"));
            return;
        }
        AppDatabase.databaseWriteExecutor.execute(() -> {
            try {
                ensureVendor(origin, token, vendorId);
                OrderItemEntity cached = database.orderDao().itemById(itemId);
                if (cached == null || !vendorId.equals(cached.vendorAccountId)) {
                    deliver(callback, RepositoryResult.failure(RepositoryResult.Code.ROLE_MISMATCH, "This order item does not belong to your store"));
                    return;
                }
                String next = nextStatus(cached.vendorStatus);
                if (next == null) {
                    deliver(callback, RepositoryResult.failure(RepositoryResult.Code.VALIDATION, "This order item cannot advance further"));
                    return;
                }
                JsonObject body = new JsonObject(); body.addProperty("status", next);
                RemoteApi api = new RemoteApi(origin, token);
                api.request("PUT", "/order-items/" + RemoteApi.segment(itemId) + "/status", body);
                ensureVendor(origin, token, vendorId);
                // Read the authoritative aggregate; another vendor may still have an earlier item.
                JsonObject orders = api.request("GET", "/orders", null).getAsJsonObject();
                ensureVendor(origin, token, vendorId);
                RemoteSync.cacheOrders(database, orders);
                deliver(callback, RepositoryResult.success(true));
            } catch (RuntimeException failure) { deliver(callback, RemoteSync.failure(failure)); }
        });
    }
    private static void ensureVendor(String origin, String token, String vendorId) {
        RemoteSync.ensureCurrent(origin, token);
        if (!isVendor(vendorId)) throw new RemoteApi.Failure(401, "Your account changed. Open your orders again.");
    }

    public static String nextStatus(String status) {
        if ("PLACED".equals(status)) return "ACCEPTED";
        if ("ACCEPTED".equals(status)) return "READY";
        if ("READY".equals(status)) return "COMPLETED";
        return null;
    }
    private static int statusRank(String status) {
        if ("COMPLETED".equals(status)) return 3;
        if ("READY".equals(status)) return 2;
        if ("ACCEPTED".equals(status)) return 1;
        return 0;
    }
    private static boolean isCustomer(String accountId) {
        UserSession session = UserSession.get();
        return session.isAuthenticated() && session.isCustomer() && session.getAccountId().equals(accountId);
    }
    private static boolean isVendor(String accountId) {
        UserSession session = UserSession.get();
        return session.isAuthenticated() && session.isSeller() && session.getAccountId().equals(accountId);
    }
    private static <T> LiveData<List<T>> scoped(LiveData<List<T>> source, BooleanSupplier allowed) {
        MediatorLiveData<List<T>> result = new MediatorLiveData<>(Collections.emptyList());
        Runnable refresh = () -> {
            List<T> rows = source.getValue();
            result.setValue(allowed.getAsBoolean() && rows != null ? rows : Collections.emptyList());
        };
        result.addSource(source, ignored -> refresh.run());
        result.addSource(UserSession.get().sessionChanges(), ignored -> refresh.run());
        return result;
    }
    private static <T> LiveData<List<T>> empty() { return new MutableLiveData<>(Collections.emptyList()); }
    private <T> void deliver(Consumer<RepositoryResult<T>> callback, RepositoryResult<T> value) {
        if (Looper.myLooper() == Looper.getMainLooper()) callback.accept(value);
        else main.post(() -> callback.accept(value));
    }
}
