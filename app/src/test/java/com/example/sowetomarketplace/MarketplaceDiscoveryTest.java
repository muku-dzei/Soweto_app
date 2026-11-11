package com.example.sowetomarketplace;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;
import android.os.Looper;
import android.widget.TextView;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;
import com.example.sowetomarketplace.data.local.*;
import com.example.sowetomarketplace.data.model.*;
import com.example.sowetomarketplace.data.repo.*;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
@RunWith(RobolectricTestRunner.class) @Config(sdk=34)
public class MarketplaceDiscoveryTest {
 @Before public void setup() throws Exception {
  AppDatabase.databaseWriteExecutor.submit(()->{}).get(5,TimeUnit.SECONDS);
  MarketRepository.resetForTests();AppDatabase.resetForTests();
  RuntimeEnvironment.getApplication().deleteDatabase("soweto_market_database");
  UserSession.get().logout();
 }
 private void waitFor(BooleanSupplier condition) throws Exception {
  long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(8);
  while(!condition.getAsBoolean()&&System.nanoTime()<end){shadowOf(Looper.getMainLooper()).idle();Thread.sleep(20);}
  assertTrue("Expected catalog update",condition.getAsBoolean());
 }
 @Test public void vendorTrendsAreNotLabelledAsOwnedInventory() {
  UserSession.get().loginAsSeller("Vendor","owner@catalog.test","My shop");
  MainActivity view=Robolectric.buildActivity(MainActivity.class).setup().get();
  ((BottomNavigationView)view.findViewById(R.id.bottomNav)).setSelectedItemId(R.id.tab_trends);
  String title=((TextView)view.findViewById(R.id.tvSectionTitle)).getText().toString();
  assertTrue(title.toLowerCase(Locale.ROOT).contains("trending"));
  assertFalse(title.contains("My Store"));
  assertTrue("Vendor marketplace filters must be visible",view.findViewById(R.id.category_games).isShown());
  assertTrue(view.findViewById(R.id.category_electronics).isShown());
 }
 @Test public void addedCatalogSurvivesReopenWithoutRestockingSoldItems() throws Exception {
  AppDatabase db=AppDatabase.getDatabase(RuntimeEnvironment.getApplication());
  List<ProductEntity> first=AppDatabase.databaseWriteExecutor.submit(()->db.productDao().getAllProductsSync()).get(5,TimeUnit.SECONDS);
  for(String id:Arrays.asList("catalog-shawarma","catalog-eggs","catalog-controller","catalog-phone","catalog-laptop","catalog-chess"))
   assertTrue("Missing product "+id,first.stream().anyMatch(p->id.equals(p.id)));
  ProductEntity eggs=first.stream().filter(p->p.id.equals("catalog-eggs")).findFirst().get();
  eggs.stockQuantity=0;eggs.listingStatus="PAUSED";
  AppDatabase.databaseWriteExecutor.submit(()->db.productDao().insert(eggs)).get(5,TimeUnit.SECONDS);
  AppDatabase.resetForTests();
  AppDatabase reopened=AppDatabase.getDatabase(RuntimeEnvironment.getApplication());
  ProductEntity saved=AppDatabase.databaseWriteExecutor.submit(()->reopened.productDao().byId("catalog-eggs")).get(5,TimeUnit.SECONDS);
  assertEquals(0,saved.stockQuantity);assertEquals("PAUSED",saved.listingStatus);
 }
 @Test public void trendingIncludesMoreThanThreeActiveOffersAndNewCategories() throws Exception {
  MarketRepository.init(RuntimeEnvironment.getApplication());
  LiveData<List<Product>> list=MarketRepository.get().trends();Observer<List<Product>> listener=v->{};
  list.observeForever(listener);
  waitFor(()->list.getValue()!=null&&!list.getValue().isEmpty());
  assertTrue(list.getValue().size()>3);
  assertTrue(list.getValue().stream().anyMatch(p->"catalog-shawarma".equals(p.id)));
  assertTrue(list.getValue().stream().anyMatch(p->"catalog-controller".equals(p.id)));
  assertTrue(list.getValue().stream().anyMatch(p->"catalog-phone".equals(p.id)));
  list.removeObserver(listener);
 }
}
