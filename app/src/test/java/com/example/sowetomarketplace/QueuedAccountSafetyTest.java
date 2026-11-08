package com.example.sowetomarketplace;

import static org.junit.Assert.*;
import android.os.Looper;
import com.example.sowetomarketplace.data.local.*;
import com.example.sowetomarketplace.data.model.*;
import com.example.sowetomarketplace.data.remote.*;
import com.example.sowetomarketplace.data.repo.*;
import java.io.*;
import java.net.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class) @Config(sdk=34)
public class QueuedAccountSafetyTest {
 private ServerSocket server;private ExecutorService http;private AtomicInteger posts;private AppDatabase db;
 @Before public void setup()throws Exception{
  RemoteSync.initialize(RuntimeEnvironment.getApplication());UserSession.get().logout();AppDatabase.resetForTests();MarketRepository.resetForTests();CartRepository.resetForTests();
  posts=new AtomicInteger();server=new ServerSocket(0,10,InetAddress.getByName("127.0.0.1"));http=Executors.newSingleThreadExecutor();
  http.submit(()->{while(!server.isClosed())try(Socket socket=server.accept()){
   BufferedReader in=new BufferedReader(new InputStreamReader(socket.getInputStream()));String first=in.readLine(),line;int length=0;
   while((line=in.readLine())!=null&&!line.isEmpty())if(line.toLowerCase(java.util.Locale.ROOT).startsWith("content-length:"))length=Integer.parseInt(line.split(":")[1].trim());
   for(int i=0;i<length;i++)in.read();if(first!=null&&first.startsWith("POST"))posts.incrementAndGet();
   byte[] body="{\"message\":\"Unavailable\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8);
   socket.getOutputStream().write(("HTTP/1.1 503 Unavailable\r\nContent-Type: application/json\r\nContent-Length: "+body.length+"\r\nConnection: close\r\n\r\n").getBytes());socket.getOutputStream().write(body);socket.getOutputStream().flush();
  }catch(IOException ignored){}});
  RemoteConfig.select("http://127.0.0.1:"+server.getLocalPort(),true);db=AppDatabase.getDatabase(RuntimeEnvironment.getApplication());
  AppDatabase.databaseWriteExecutor.submit(()->db.productDao().getCount()).get(5,TimeUnit.SECONDS);
 }
 @After public void close()throws Exception{AppDatabase.databaseWriteExecutor.submit(()->{}).get(10,TimeUnit.SECONDS);UserSession.get().logout();AppDatabase.resetForTests();RemoteConfig.select("",true);MarketRepository.resetForTests();server.close();http.shutdownNow();}
 private void user(String id,String role){UserSession.get().authenticate(new AccountEntity(id,id+"@queue.test",id,role,"Shop","","",1));RemoteConfig.setToken("session-"+id);}
 private CountDownLatch block()throws Exception{CountDownLatch entered=new CountDownLatch(1),release=new CountDownLatch(1);AppDatabase.databaseWriteExecutor.execute(()->{entered.countDown();try{release.await(10,TimeUnit.SECONDS);}catch(InterruptedException e){Thread.currentThread().interrupt();}});assertTrue(entered.await(5,TimeUnit.SECONDS));return release;}
 private void done(AtomicReference<?> result)throws Exception{long end=System.nanoTime()+10_000_000_000L;while(result.get()==null&&System.nanoTime()<end){shadowOf(Looper.getMainLooper()).idle();Thread.sleep(10);}assertNotNull(result.get());}
 @Test public void queuedCheckoutCannotUseTheNextCustomersToken()throws Exception{
  user("a","CUSTOMER");AppDatabase.databaseWriteExecutor.submit(()->{Product p=new Product("q","Tomatoes","","Food",20,"ZMW","","Shop","",0,0,false);db.productDao().insert(ProductEntity.fromDomain(p));db.cartDao().save(new PersistedCartEntity("a","q",1,1));}).get();
  CountDownLatch release=block();AtomicReference<RepositoryResult<DemoOrderEntity>> result=new AtomicReference<>();
  new CheckoutRepository(db).placeOrder(new CheckoutRepository.Request("a","PICKUP","","","CASH_SIMULATED"),result::set);user("b","CUSTOMER");release.countDown();done(result);
  assertFalse(result.get().isSuccess());assertEquals("No stale-account POST may be sent",0,posts.get());
 }
 @Test public void queuedListingCannotPublishAsTheNextVendor()throws Exception{
  user("a","SELLER");MarketRepository.init(RuntimeEnvironment.getApplication());CountDownLatch release=block();AtomicReference<RepositoryResult<Product>> result=new AtomicReference<>();
  MarketRepository.get().saveOwnedProduct(new Product("new-q","Rice","","Food",25,"ZMW","","Shop","",0,0,false),"a",result::set);
  user("b","SELLER");release.countDown();done(result);assertFalse(result.get().isSuccess());assertEquals("No stale seller request may be sent",0,posts.get());
 }
}
