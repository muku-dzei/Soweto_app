package com.example.sowetomarketplace;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.net.Uri;
import android.os.Looper;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;
import com.example.sowetomarketplace.data.local.*;
import com.example.sowetomarketplace.data.model.UserSession;
import com.example.sowetomarketplace.data.remote.*;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.soweto.server.MarketplaceServer;
import java.io.File;
import java.net.InetSocketAddress;
import java.net.URL;
import java.nio.file.Files;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import org.junit.*;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** Exercises real Android photo reads and review refreshes against the Java HTTP service. */
@RunWith(RobolectricTestRunner.class) @Config(sdk=34)
public class RemoteSyncIntegrationTest {
    @Rule public TemporaryFolder temporary=new TemporaryFolder();
    private MarketplaceServer server;
    private AppDatabase db;
    private String origin;

    @Before public void start() throws Exception {
        RemoteSync.initialize(RuntimeEnvironment.getApplication());
        UserSession.get().logout();
        AppDatabase.resetForTests();
        server=new MarketplaceServer(temporary.newFolder().toPath().resolve("market.sqlite"),
                new InetSocketAddress("127.0.0.1",0),Map.of());
        server.start();origin="http://127.0.0.1:"+server.getPort();
        RemoteConfig.select(origin,true);
        db=AppDatabase.getDatabase(RuntimeEnvironment.getApplication());
        AppDatabase.databaseWriteExecutor.submit(()->db.reviewDao().clearAll()).get(10,TimeUnit.SECONDS);
    }

    @After public void stop() throws Exception {
        AppDatabase.databaseWriteExecutor.submit(()->{}).get(10,TimeUnit.SECONDS);
        UserSession.get().logout();AppDatabase.resetForTests();RemoteConfig.select("",true);
        server.close();
    }

    @Test public void pngPhotoWithJpegFilenameUploadsUsingItsActualBytes() throws Exception {
        JsonObject seller=register("SELLER","photo@example.test");activate(seller);
        byte[] png=Base64.getDecoder().decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aagAAAABJRU5ErkJggg==");
        File photo=new File(RuntimeEnvironment.getApplication().getCacheDir(),"gallery-photo.jpg");
        Files.write(photo.toPath(),png);
        String path=RemoteSync.uploadImage(Uri.fromFile(photo).toString());
        assertTrue(path.startsWith("/api/v1/images/"));
        java.net.URLConnection downloaded=new URL(origin+path).openConnection();
        downloaded.setConnectTimeout(5000);downloaded.setReadTimeout(5000);
        assertEquals("image/png",downloaded.getContentType());
        try(java.io.InputStream bytes=downloaded.getInputStream()) {assertArrayEquals(png,bytes.readAllBytes());}
    }

    @Test public void vendorRefreshLoadsBuyerReviewIntoAnEmptyVendorPhoneCache() throws Exception {
        verifyVendorReviewRefresh(false);
    }

    @Test public void vendorRefreshRetainsGenuineReviewsAfterListingDeletion() throws Exception {
        verifyVendorReviewRefresh(true);
    }

    private void verifyVendorReviewRefresh(boolean deleteListing) throws Exception {
        JsonObject seller=register("SELLER","vendor@example.test"), buyer=register("CUSTOMER","buyer@example.test");
        RemoteApi sellerApi=new RemoteApi(origin,seller.get("token").getAsString());
        RemoteApi buyerApi=new RemoteApi(origin,buyer.get("token").getAsString());
        String vendorId=seller.getAsJsonObject("account").get("accountId").getAsString();
        JsonObject product=json("{\"id\":\"last-harvest\",\"title\":\"Fresh tomatoes\",\"description\":\"Local harvest\",\"category\":\"Food\",\"price\":20,\"stockQuantity\":1,\"pickupEnabled\":true,\"deliveryEnabled\":true}");
        sellerApi.request("POST","/products",product);
        JsonObject placed=buyerApi.request("POST","/orders",json("{\"items\":[{\"productId\":\"last-harvest\",\"quantity\":1}],\"fulfillmentMethod\":\"PICKUP\",\"paymentMethod\":\"CASH_SIMULATED\"}")).getAsJsonObject();
        String itemId=placed.getAsJsonArray("items").get(0).getAsJsonObject().get("orderItemId").getAsString();
        for(String status:List.of("ACCEPTED","READY","COMPLETED")) {
            JsonObject body=new JsonObject();body.addProperty("status",status);
            sellerApi.request("PUT","/order-items/"+itemId+"/status",body);
        }
        JsonObject input=new JsonObject();input.addProperty("orderItemId",itemId);input.addProperty("rating",5);input.addProperty("comment","Genuine buyer review from another phone");
        JsonObject created=buyerApi.request("POST","/reviews",input).getAsJsonObject();
        if(deleteListing)sellerApi.request("DELETE","/products/last-harvest",null);
        // The sold-out product is absent from /catalog: reviews must follow /products/mine.
        assertEquals(0,new RemoteApi(origin,"").request("GET","/catalog",null).getAsJsonObject().getAsJsonArray("products").size());
        AppDatabase.databaseWriteExecutor.submit(()->db.reviewDao().clearAll()).get(10,TimeUnit.SECONDS);
        assertTrue(AppDatabase.databaseWriteExecutor.submit(()->db.reviewDao().allSync().isEmpty()).get());
        activate(seller);
        LiveData<List<ReviewEntity>> vendorReviews=db.reviewDao().byVendor(vendorId);
        Observer<List<ReviewEntity>> observer=rows->{};vendorReviews.observeForever(observer);
        try {
            awaitValue(()->vendorReviews.getValue()!=null);
            AtomicBoolean complete=new AtomicBoolean();AtomicReference<String> error=new AtomicReference<>();
            RemoteSync.refresh(message->{error.set(message);complete.set(true);});
            awaitValue(complete::get);assertNull(error.get());
            AppDatabase.databaseWriteExecutor.submit(()->{}).get(10,TimeUnit.SECONDS);
            awaitValue(()->vendorReviews.getValue()!=null&&!vendorReviews.getValue().isEmpty());
            assertEquals(1,vendorReviews.getValue().size());
            ReviewEntity cached=vendorReviews.getValue().get(0);
            assertEquals(created.get("reviewId").getAsString(),cached.reviewId);
            assertEquals(vendorId,cached.vendorAccountId);
            assertEquals("Genuine buyer review from another phone",cached.comment);
        } finally {vendorReviews.removeObserver(observer);}
    }

    private JsonObject register(String role,String email) {
        JsonObject input=new JsonObject();input.addProperty("role",role);input.addProperty("email",email);
        input.addProperty("password","Integration-test-123!");input.addProperty("displayName",role+" name");input.addProperty("storeName","Local store");
        return new RemoteApi(origin,"").request("POST","/auth/register",input).getAsJsonObject();
    }
    private void activate(JsonObject session) {
        UserSession.get().authenticate(RemoteSync.account(session.get("account")));
        RemoteConfig.setToken(session.get("token").getAsString());
    }
    private static JsonObject json(String text) {return JsonParser.parseString(text).getAsJsonObject();}
    private void awaitValue(BooleanSupplier condition) throws Exception {
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(8);
        while(!condition.getAsBoolean()&&System.nanoTime()<deadline) {shadowOf(Looper.getMainLooper()).idle();Thread.sleep(10);}
        assertTrue("Expected Android cache/refresh result was not delivered",condition.getAsBoolean());
    }
}
