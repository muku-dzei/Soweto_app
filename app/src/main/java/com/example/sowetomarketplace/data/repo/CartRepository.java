package com.example.sowetomarketplace.data.repo;

import android.content.Context;
import android.os.Looper;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import com.example.sowetomarketplace.data.local.AppDatabase;
import com.example.sowetomarketplace.data.local.PersistedCartEntity;
import com.example.sowetomarketplace.data.local.ProductEntity;
import com.example.sowetomarketplace.data.model.CartItem;
import com.example.sowetomarketplace.data.model.Product;
import com.example.sowetomarketplace.data.model.UserSession;
import java.util.ArrayList;
import java.util.List;

public class CartRepository {
    private static CartRepository INSTANCE;
    private final MutableLiveData<List<CartItem>> live = new MutableLiveData<>(new ArrayList<>());
    private final List<CartItem> items = new ArrayList<>();
    private AppDatabase database;
    private String accountId = "";

    public static synchronized void init(Context context) {
        if (INSTANCE == null) INSTANCE = new CartRepository();
        INSTANCE.database = AppDatabase.getDatabase(context);
    }
    public static synchronized CartRepository get() { if (INSTANCE == null) INSTANCE = new CartRepository(); return INSTANCE; }
    public static synchronized void resetForTests() { INSTANCE = null; }
    private CartRepository() {}

    public LiveData<List<CartItem>> getCartItems() { return live; }
    public synchronized void loadForAccount(String newAccountId) {
        accountId = newAccountId == null ? "" : newAccountId;
        if (database == null || accountId.isEmpty()) return;
        AppDatabase.databaseWriteExecutor.execute(() -> {
            List<CartItem> restored = new ArrayList<>();
            for (PersistedCartEntity saved : database.cartDao().itemsSync(accountId)) {
                ProductEntity product = database.productDao().byId(saved.productId);
                if (product != null && saved.quantity > 0) restored.add(new CartItem(product.toDomain(), saved.quantity));
            }
            synchronized (this) { items.clear(); items.addAll(restored); publish(); }
        });
    }
    public synchronized void addToCart(Product product) {
        if (product == null) return;
        CartItem existing = find(product.id);
        if (existing == null) items.add(new CartItem(product, 1)); else existing.quantity++;
        persist(product.id); publish();
    }
    public synchronized void removeFromCart(CartItem item) {
        if (item == null) return; items.removeIf(value -> value.product.id.equalsIgnoreCase(item.product.id));
        if (canPersist()) AppDatabase.databaseWriteExecutor.execute(() -> database.cartDao().remove(accountId, item.product.id));
        publish();
    }
    public synchronized void updateQuantity(CartItem item, int delta) {
        if (item == null) return; CartItem stored = find(item.product.id); if (stored == null) return;
        stored.quantity += delta;
        if (stored.quantity <= 0) removeFromCart(stored); else { persist(stored.product.id); publish(); }
    }
    public synchronized void clearCart() {
        items.clear(); if (canPersist()) AppDatabase.databaseWriteExecutor.execute(() -> database.cartDao().clear(accountId)); publish();
    }
    public synchronized void clearMemoryAfterCheckout() { items.clear(); publish(); }
    public synchronized long getSubtotalMinor() { long total=0; for(CartItem item:items) total += Math.round(item.product.price*100d)*item.quantity; return total; }
    public synchronized double getSubtotal() { return getSubtotalMinor()/100d; }
    public synchronized double getDeliveryFee() { return items.isEmpty()?0:25; }
    public synchronized double getTotalAmount() { return getSubtotal()+getDeliveryFee(); }
    public synchronized int getTotalItemCount() { int count=0; for(CartItem item:items)count+=item.quantity; return count; }

    private CartItem find(String productId){for(CartItem item:items)if(item.product.id.equalsIgnoreCase(productId))return item;return null;}
    private boolean canPersist(){return database!=null && accountId!=null && !accountId.isEmpty() && UserSession.get().isAuthenticated();}
    private void persist(String productId){
        CartItem item=find(productId); if(item==null||!canPersist())return;
        String owner=accountId; int quantity=item.quantity;
        AppDatabase.databaseWriteExecutor.execute(() -> database.cartDao().save(new PersistedCartEntity(owner,productId,quantity,System.currentTimeMillis())));
    }
    private void publish(){List<CartItem> snapshot=new ArrayList<>();for(CartItem item:items)snapshot.add(new CartItem(item.product,item.quantity));if(Looper.myLooper()==Looper.getMainLooper())live.setValue(snapshot);else live.postValue(snapshot);}
}
