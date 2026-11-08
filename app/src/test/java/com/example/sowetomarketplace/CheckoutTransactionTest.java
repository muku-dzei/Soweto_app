package com.example.sowetomarketplace;

import static org.junit.Assert.*;
import androidx.room.Room;
import com.example.sowetomarketplace.data.local.*;
import com.example.sowetomarketplace.data.model.Product;
import com.example.sowetomarketplace.data.repo.CheckoutRepository;
import com.example.sowetomarketplace.data.repo.RepositoryResult;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class) @Config(sdk=34)
public class CheckoutTransactionTest {
 private AppDatabase db; private CheckoutRepository checkout;
 @Before public void setup(){ db=Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(),AppDatabase.class).allowMainThreadQueries().build(); checkout=new CheckoutRepository(db); com.example.sowetomarketplace.data.model.UserSession.get().authenticate(new AccountEntity("buyer","buyer@test.example","Buyer","CUSTOMER",null,"","",1)); }
 @After public void close(){db.close();com.example.sowetomarketplace.data.model.UserSession.get().logout();}
 @Test public void checkoutAtomicallyCreatesOrderReducesStockAndClearsCart() throws Exception {
  Product p=new Product("p","Bowl","Local","HOME",25.50,"ZMW","","Store","",0,0,false); p.stockQuantity=3;p.sellerAccountId="vendor";p.listingStatus="LIVE";
  db.productDao().insert(ProductEntity.fromDomain(p)); db.cartDao().save(new PersistedCartEntity("buyer","p",2,1));
  RepositoryResult<DemoOrderEntity> result=place(new CheckoutRepository.Request("buyer","DELIVERY","123 Road","Leave at gate","CASH_SIMULATED"));
  assertTrue(result.isSuccess()); assertEquals(5100,result.value.subtotalMinor); assertEquals(2500,result.value.deliveryFeeMinor); assertEquals(7600,result.value.totalMinor);
  assertEquals(1,db.productDao().byId("p").stockQuantity); assertTrue(db.cartDao().itemsSync("buyer").isEmpty()); assertEquals(1,db.orderDao().itemsSync(result.value.orderId).size());
 }
 @Test public void insufficientStockRollsBackEverything() throws Exception {
  Product p=new Product("p","Bowl","Local","HOME",25,"ZMW","","Store","",0,0,false); p.stockQuantity=1;p.sellerAccountId="vendor";p.listingStatus="LIVE";
  db.productDao().insert(ProductEntity.fromDomain(p)); db.cartDao().save(new PersistedCartEntity("buyer","p",2,1));
  RepositoryResult<DemoOrderEntity> result=place(new CheckoutRepository.Request("buyer","PICKUP","Market","","MOBILE_MONEY_SIMULATED"));
  assertEquals(RepositoryResult.Code.INSUFFICIENT_STOCK,result.code); assertEquals(1,db.productDao().byId("p").stockQuantity); assertEquals(1,db.cartDao().itemsSync("buyer").size()); assertTrue(db.orderDao().ordersSync("buyer").isEmpty());
 }
 private RepositoryResult<DemoOrderEntity> place(CheckoutRepository.Request request)throws Exception{CountDownLatch l=new CountDownLatch(1);AtomicReference<RepositoryResult<DemoOrderEntity>> r=new AtomicReference<>();checkout.placeOrder(request,v->{r.set(v);l.countDown();});assertTrue(l.await(5, TimeUnit.SECONDS));return r.get();}
}
