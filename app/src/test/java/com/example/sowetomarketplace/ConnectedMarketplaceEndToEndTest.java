package com.example.sowetomarketplace;

import static org.junit.Assert.*;
import android.os.Looper;
import com.example.sowetomarketplace.data.local.*;
import com.example.sowetomarketplace.data.model.*;
import com.example.sowetomarketplace.data.remote.*;
import com.example.sowetomarketplace.data.repo.*;
import com.soweto.server.MarketplaceServer;
import java.net.InetSocketAddress;
import java.nio.file.*;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import static org.robolectric.Shadows.shadowOf;

/** Actual Android facades -> HTTP -> persistent Java server; no mocked business logic. */
@RunWith(RobolectricTestRunner.class) @Config(sdk=34)
public class ConnectedMarketplaceEndToEndTest {
 private MarketplaceServer server;private AppDatabase db;
 private static final String PASSWORD="Prototype-test-123!";
 @Before public void start()throws Exception{
  RemoteSync.initialize(RuntimeEnvironment.getApplication());UserSession.get().logout();AppDatabase.resetForTests();
  Path directory=Files.createTempDirectory("soweto-connected-");
  server=new MarketplaceServer(directory.resolve("market.db"),new InetSocketAddress("127.0.0.1",0),Map.of("MARKET_ADMIN_EMAIL","admin@e2e.test","MARKET_ADMIN_PASSWORD",PASSWORD));server.start();
  RemoteConfig.select("http://127.0.0.1:"+server.getPort(),true);resetRepos();db=AppDatabase.getDatabase(RuntimeEnvironment.getApplication());CartRepository.init(RuntimeEnvironment.getApplication());
 }
 @After public void close()throws Exception{
  AppDatabase.databaseWriteExecutor.submit(()->{}).get(10,java.util.concurrent.TimeUnit.SECONDS);
  UserSession.get().logout();AppDatabase.resetForTests();RemoteConfig.select("",true);resetRepos();server.close();
 }
 private void resetRepos(){AccountRepository.resetForTests();MarketRepository.resetForTests();AdminRepository.resetForTests();ReviewRepository.resetForTests();CartRepository.resetForTests();}
 private <T> RepositoryResult<T> await(Consumer<Consumer<RepositoryResult<T>>> operation)throws Exception{
  AtomicReference<RepositoryResult<T>> output=new AtomicReference<>();operation.accept(output::set);long end=System.nanoTime()+20_000_000_000L;
  while(output.get()==null&&System.nanoTime()<end){shadowOf(Looper.getMainLooper()).idle();Thread.sleep(10);}assertNotNull("Repository callback",output.get());return output.get();
 }
 private AccountEntity register(UserSession.UserRole role,String email,String name)throws Exception{
  RepositoryResult<AccountEntity> result=await(cb->AccountRepository.get(RuntimeEnvironment.getApplication()).register(role,email,PASSWORD,name,role==UserSession.UserRole.SELLER?name:null,cb::accept));
  assertTrue(result.message,result.isSuccess());UserSession.get().authenticate(result.value);return result.value;
 }
 private void signIn(UserSession.UserRole role,String email)throws Exception{
  UserSession.get().logout();RepositoryResult<AccountEntity> result=await(cb->AccountRepository.get(RuntimeEnvironment.getApplication()).signIn(role,email,PASSWORD,cb::accept));assertTrue(result.message,result.isSuccess());UserSession.get().authenticate(result.value);
 }
 @Test public void sharedFlow()throws Exception{
  AccountEntity buyer=register(UserSession.UserRole.CUSTOMER,"dual@e2e.test","Buyer");
  UserSession.get().logout();
  AccountEntity vendor=register(UserSession.UserRole.SELLER,"dual@e2e.test","Fresh farm");
  assertNotEquals(buyer.accountId,vendor.accountId);MarketRepository.init(RuntimeEnvironment.getApplication());
  Product product=new Product("shared-tomato","Tomatoes","Fresh market produce","Fresh produce",25,"ZMW","","Fresh farm","",0,0,false);product.stockQuantity=5;product.priceUnit="kg";
  RepositoryResult<Product> saved=await(cb->MarketRepository.get().saveOwnedProduct(product,vendor.accountId,cb));assertTrue(saved.message,saved.isSuccess());
  assertEquals("kg",saved.value.priceUnit);
  // Another unauthenticated client sees the publication from the shared database.
  assertEquals(1,new RemoteApi(RemoteConfig.baseUrl(),"").request("GET","/catalog",null).getAsJsonObject().getAsJsonArray("products").size());
  signIn(UserSession.UserRole.CUSTOMER,"dual@e2e.test");CartRepository.init(RuntimeEnvironment.getApplication());
  CartRepository.get().loadForAccount(buyer.accountId);CartRepository.get().addToCart(saved.value);
  AppDatabase.databaseWriteExecutor.submit(()->{}).get(5,java.util.concurrent.TimeUnit.SECONDS);
  RepositoryResult<DemoOrderEntity> placed=await(cb->new CheckoutRepository(db).placeOrder(new CheckoutRepository.Request(buyer.accountId,"PICKUP","","","MOBILE_MONEY_SIMULATED"),cb));
  assertTrue(placed.message,placed.isSuccess());assertEquals(2500,placed.value.totalMinor);assertEquals(0,placed.value.deliveryFeeMinor);
  String itemId=AppDatabase.databaseWriteExecutor.submit(()->db.orderDao().itemsSync(placed.value.orderId).get(0).orderItemId).get();
  signIn(UserSession.UserRole.SELLER,"dual@e2e.test");
  RepositoryResult<Integer> stale=await(cb->MarketRepository.get().updateOwnedStock(
          saved.value.id,vendor.accountId,saved.value.updatedAt,5,cb));
  assertFalse("A stock edit opened before the order must fail",stale.isSuccess());
  assertEquals(4,new RemoteApi(RemoteConfig.baseUrl(),"").request("GET","/products/"+saved.value.id,null)
          .getAsJsonObject().get("stockQuantity").getAsInt());
  for(int i=0;i<3;i++){RepositoryResult<Boolean> advanced=await(cb->OrderRepository.get(RuntimeEnvironment.getApplication()).advanceItem(itemId,cb));assertTrue(advanced.message,advanced.isSuccess());}
  signIn(UserSession.UserRole.CUSTOMER,"dual@e2e.test");
  RepositoryResult<ReviewEntity> review=await(cb->ReviewRepository.get(RuntimeEnvironment.getApplication()).submit(itemId,5,"Fresh produce",cb));assertTrue(review.message,review.isSuccess());
  assertEquals("COMPLETED",AppDatabase.databaseWriteExecutor.submit(()->db.orderDao().orderById(placed.value.orderId).status).get());
  assertEquals(buyer.accountId,review.value.customerAccountId);
  signIn(UserSession.UserRole.ADMIN,"admin@e2e.test");
  RepositoryResult<Boolean> verified=await(cb->AdminRepository.get(RuntimeEnvironment.getApplication()).setVerified(vendor.accountId,true,cb));assertTrue(verified.message,verified.isSuccess());
  assertTrue(AppDatabase.databaseWriteExecutor.submit(()->db.accountDao().byId(vendor.accountId).verified).get());
  RepositoryResult<CategoryEntity> category=await(cb->AdminRepository.get(RuntimeEnvironment.getApplication()).addCategory("Harvest specials",cb));assertTrue(category.message,category.isSuccess());
 }
}
