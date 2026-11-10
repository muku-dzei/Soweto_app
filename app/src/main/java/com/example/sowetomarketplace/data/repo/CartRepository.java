package com.example.sowetomarketplace.data.repo;

import android.content.Context;
import android.os.Looper;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import com.example.sowetomarketplace.data.local.*;
import com.example.sowetomarketplace.data.model.*;
import com.example.sowetomarketplace.data.remote.RemoteConfig;
import java.util.ArrayList;
import java.util.List;

/** Account-bound cart. Queued loads/writes capture their owner and cannot publish into another account. */
public class CartRepository {
    private static CartRepository INSTANCE;
    private final MutableLiveData<List<CartItem>> live=new MutableLiveData<>(new ArrayList<>());
    private final List<CartItem> items=new ArrayList<>();
    private AppDatabase database;
    private LoadState state=new LoadState("");
    private static final class LoadState {
        final String owner; boolean loading; final List<Mutation> pending=new ArrayList<>();
        LoadState(String owner){this.owner=owner;}
    }
    private interface Mutation { void apply(List<CartItem> rows); }
    public static synchronized void init(Context context){if(INSTANCE==null)INSTANCE=new CartRepository();INSTANCE.database=AppDatabase.getDatabase(context);}
    public static synchronized CartRepository get(){if(INSTANCE==null)INSTANCE=new CartRepository();return INSTANCE;}
    public static synchronized void resetForTests(){INSTANCE=null;}
    private CartRepository(){}
    public LiveData<List<CartItem>> getCartItems(){return live;}
    public synchronized void detach(){state=new LoadState("");items.clear();publish();}
    public synchronized void loadForAccount(String id){
        final String owner=id==null?"":id;
        if(owner.equals(state.owner))return;
        state=new LoadState(owner);items.clear();publish();
        if(database==null||owner.isEmpty())return;
        final LoadState load=state;final AppDatabase db=database;load.loading=true;
        AppDatabase.databaseWriteExecutor.execute(()->{
            List<CartItem> restored=new ArrayList<>();
            for(PersistedCartEntity saved:db.cartDao().itemsSync(owner)){
                ProductEntity product=db.productDao().byId(saved.productId);
                if(product!=null&&canPurchase(product.toDomain())&&saved.quantity>0)
                    restored.add(new CartItem(product.toDomain(),Math.min(MarketLimits.MAX_QUANTITY,Math.min(saved.quantity,product.stockQuantity))));
            }
            synchronized(this){
                for(Mutation mutation:load.pending)mutation.apply(restored);
                load.loading=false;load.pending.clear();
                saveSnapshot(db,owner,restored);
                if(state==load){items.clear();items.addAll(restored);publish();}
            }
        });
    }
    private void bindCurrent(){UserSession session=UserSession.get();if(session.isAuthenticated()&&session.isCustomer()&&!session.getAccountId().equals(state.owner))loadForAccount(session.getAccountId());}
    public synchronized void addToCart(Product product){
        if(!canPurchase(product))return;bindCurrent();
        mutate(rows->{CartItem item=find(rows,product.id);if(item==null)rows.add(new CartItem(product,1));else if(item.quantity<Math.min(MarketLimits.MAX_QUANTITY,product.stockQuantity))item.quantity++;});
    }
    public synchronized void removeFromCart(CartItem item){if(item==null)return;bindCurrent();String id=item.product.id;mutate(rows->rows.removeIf(row->row.product.id.equals(id)));}
    public synchronized void updateQuantity(CartItem item,int delta){
        if(item==null)return;bindCurrent();String id=item.product.id;
        mutate(rows->{CartItem found=find(rows,id);if(found==null)return;long quantity=(long)found.quantity+delta;
            if(quantity<=0)rows.remove(found);else found.quantity=(int)Math.min(MarketLimits.MAX_QUANTITY,Math.min(found.product.stockQuantity,quantity));});
    }
    public synchronized void clearCart(){bindCurrent();mutate(List::clear);}
    public synchronized void clearMemoryAfterCheckout(){state=new LoadState(state.owner);items.clear();publish();}
    public synchronized long getSubtotalMinor(){long total=0;for(CartItem item:items)total+=Math.round(item.product.price*100d)*item.quantity;return total;}
    public synchronized double getSubtotal(){return getSubtotalMinor()/100d;}
    public synchronized double getDeliveryFee(){return items.isEmpty()?0:25;}
    public synchronized double getTotalAmount(){return getSubtotal()+getDeliveryFee();}
    public synchronized int getTotalItemCount(){int total=0;for(CartItem item:items)total+=item.quantity;return total;}
    private void mutate(Mutation mutation){
        mutation.apply(items);if(state.loading)state.pending.add(mutation);
        else if(database!=null&&!state.owner.isEmpty()){
            String owner=state.owner;AppDatabase db=database;List<CartItem> snapshot=copy(items);
            AppDatabase.databaseWriteExecutor.execute(()->saveSnapshot(db,owner,snapshot));
        }publish();
    }
    private static void saveSnapshot(AppDatabase db,String owner,List<CartItem> rows){
        db.runInTransaction(()->{db.cartDao().clear(owner);for(CartItem item:rows)db.cartDao().save(new PersistedCartEntity(owner,item.product.id,item.quantity,System.currentTimeMillis()));});
    }
    public static boolean canPurchase(Product product) {
        return product != null && (product.sellerAccountId != null || !RemoteConfig.enabled())
                && MarketLimits.validPrice(product.price) && !product.isDraft && product.stockQuantity > 0
                && ("LIVE".equals(product.listingStatus) || "LOW_STOCK".equals(product.listingStatus));
    }
    private static CartItem find(List<CartItem> rows,String id){for(CartItem row:rows)if(row.product.id.equals(id))return row;return null;}
    private static List<CartItem> copy(List<CartItem> rows){List<CartItem> result=new ArrayList<>();for(CartItem row:rows)result.add(new CartItem(row.product,row.quantity));return result;}
    private void publish(){List<CartItem> snapshot=copy(items);if(Looper.myLooper()==Looper.getMainLooper())live.setValue(snapshot);else live.postValue(snapshot);}
}
