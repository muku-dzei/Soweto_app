package com.example.sowetomarketplace;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;
import android.content.Intent;
import android.os.Looper;
import android.widget.TextView;
import android.view.View;
import com.example.sowetomarketplace.data.local.*;
import com.example.sowetomarketplace.data.model.*;
import com.example.sowetomarketplace.data.repo.*;
import com.example.sowetomarketplace.ui.product.ProductDetailActivity;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class) @Config(sdk=34)
public class ProductDetailTest {
    private AppDatabase db;
    @Before public void setup() throws Exception {
        AppDatabase.databaseWriteExecutor.submit(() -> {}).get(5, TimeUnit.SECONDS);
        MarketRepository.resetForTests(); ReviewRepository.resetForTests(); CartRepository.resetForTests(); AppDatabase.resetForTests();
        RuntimeEnvironment.getApplication().deleteDatabase("soweto_market_database");
        UserSession.get().loginAsCustomer("Customer", "detail-customer@example.test");
        db = AppDatabase.getDatabase(RuntimeEnvironment.getApplication());
        CartRepository.init(RuntimeEnvironment.getApplication()); MarketRepository.init(RuntimeEnvironment.getApplication());
    }
    private Product seed(String id) throws Exception {
        Product product = new Product(id, "Detailed basket", "Handwoven in Lusaka", "Home & Decor", 40.50, "ZMW", "", "Basket Store", "", 0, 0, false, 6, 19);
        product.sellerAccountId="vendor"; product.priceUnit="bag"; product.sellerLocation="Stall 21"; product.stockQuantity=4;
        AppDatabase.databaseWriteExecutor.submit(() -> db.productDao().insert(ProductEntity.fromDomain(product))).get(5, TimeUnit.SECONDS);
        return product;
    }
    private ProductDetailActivity open(String id) {
        return Robolectric.buildActivity(ProductDetailActivity.class,
                new Intent(RuntimeEnvironment.getApplication(), ProductDetailActivity.class).putExtra("product_id",id)).setup().get();
    }
    private View view(ProductDetailActivity screen, String id) { return screen.findViewById(screen.getResources().getIdentifier(id,"id",screen.getPackageName())); }
    private String text(ProductDetailActivity screen, String id) { return ((TextView)view(screen,id)).getText().toString(); }
    @Test public void detailShowsStoredMetadataAndActualReviewAverage() throws Exception {
        seed("detail");
        AppDatabase.databaseWriteExecutor.submit(() -> {
            db.reviewDao().upsert(new ReviewEntity("r1","i1","detail","vendor","c1","Buyer One",5,"Strong weaving",1));
            db.reviewDao().upsert(new ReviewEntity("r2","i2","detail","vendor","c2","Buyer Two",3,"Useful basket",2));
        }).get(5, TimeUnit.SECONDS);
        ProductDetailActivity screen=open("detail");
        assertNotNull("A product detail screen must expose the full product",view(screen,"textDetailTitle"));
        await(() -> text(screen,"textDetailTitle").equals("Detailed basket"));
        assertTrue(text(screen,"textDetailPrice").contains("bag"));
        assertTrue(text(screen,"textDetailDescription").contains("Handwoven"));
        assertTrue(text(screen,"textDetailSeller").contains("Basket Store"));
        assertTrue(text(screen,"textDetailLocation").contains("Stall 21"));
        await(() -> text(screen,"textDetailRating").contains("4.0 / 5"));
        assertTrue(text(screen,"textDetailRating").contains("2 reviews"));
    }
    @Test public void onlyCustomersCanAddAvailableProducts() throws Exception {
        seed("buy"); ProductDetailActivity customer=open("buy");
        assertNotNull(view(customer,"buttonDetailAddToCart")); await(() -> view(customer,"buttonDetailAddToCart").isEnabled());
        view(customer,"buttonDetailAddToCart").performClick(); assertEquals(1,CartRepository.get().getTotalItemCount());
        UserSession.get().loginAsSeller("Seller","seller@example.test","Store");
        ProductDetailActivity seller=open("buy"); await(() -> text(seller,"textDetailTitle").equals("Detailed basket"));
        assertFalse(view(seller,"buttonDetailAddToCart").isEnabled());
    }
    @Test public void unratedProductDoesNotInventRating() throws Exception {
        seed("unrated"); ProductDetailActivity screen=open("unrated");
        assertNotNull(view(screen,"textDetailRating"));
        await(() -> text(screen,"textDetailTitle").equals("Detailed basket"));
        assertEquals("No reviews yet",text(screen,"textDetailRating"));
    }
    private static void await(BooleanSupplier condition) throws Exception {
        long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(6);
        while(!condition.getAsBoolean()&&System.nanoTime()<until){shadowOf(Looper.getMainLooper()).idle();Thread.sleep(15);}
        assertTrue("Expected detail update",condition.getAsBoolean());
    }
}
