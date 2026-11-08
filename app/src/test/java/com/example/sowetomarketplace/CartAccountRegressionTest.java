package com.example.sowetomarketplace;

import static org.junit.Assert.*;
import android.os.Looper;
import androidx.room.Room;
import com.example.sowetomarketplace.data.local.*;
import com.example.sowetomarketplace.data.model.*;
import com.example.sowetomarketplace.data.repo.CartRepository;
import java.lang.reflect.Field;
import java.util.concurrent.TimeUnit;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class) @Config(sdk=34)
public class CartAccountRegressionTest {
 private AppDatabase db;
 @Before public void setup() throws Exception {
  CartRepository.resetForTests();UserSession.get().logout();
  db=Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(),AppDatabase.class).allowMainThreadQueries().build();
  Field field=CartRepository.class.getDeclaredField("database");field.setAccessible(true);field.set(CartRepository.get(),db);
 }
 @After public void close() throws Exception {drain();db.close();CartRepository.resetForTests();UserSession.get().logout();}
 private Product product(){Product p=new Product("regression-p","Tomatoes","Fresh","Food",20,"ZMW","","Trader","",0,0,false);p.stockQuantity=3;return p;}
 private void drain()throws Exception{AppDatabase.databaseWriteExecutor.submit(()->{}).get(5,TimeUnit.SECONDS);shadowOf(Looper.getMainLooper()).idle();AppDatabase.databaseWriteExecutor.submit(()->{}).get(5,TimeUnit.SECONDS);}
 @Test public void firstLoginAdditionSurvivesOpeningCart() throws Exception {
  Product p=product();db.productDao().insert(ProductEntity.fromDomain(p));UserSession.get().loginAsCustomer("A","a@cart.test");
  CartRepository cart=CartRepository.get();cart.addToCart(p);cart.loadForAccount(UserSession.get().getAccountId());drain();
  assertEquals("Opening cart must preserve the first home-screen addition",1,cart.getTotalItemCount());
  assertEquals(1,db.cartDao().itemsSync(UserSession.get().getAccountId()).size());
 }
 @Test public void switchingAccountDoesNotCarryThePreviousCart()throws Exception{
  Product p=product();db.productDao().insert(ProductEntity.fromDomain(p));UserSession.get().loginAsCustomer("A","a@cart.test");
  CartRepository.get().addToCart(p);drain();UserSession.get().loginAsCustomer("B","b@cart.test");
  CartRepository.get().loadForAccount(UserSession.get().getAccountId());drain();assertEquals(0,CartRepository.get().getTotalItemCount());
 }
 @Test public void quantityDoesNotExceedAvailableStock()throws Exception{
  UserSession.get().loginAsCustomer("A","a@cart.test");Product p=product();db.productDao().insert(ProductEntity.fromDomain(p));
  for(int i=0;i<6;i++)CartRepository.get().addToCart(p);drain();assertEquals(3,CartRepository.get().getTotalItemCount());
 }
}
