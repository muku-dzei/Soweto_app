package com.example.sowetomarketplace;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.content.Intent;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import com.example.sowetomarketplace.data.local.AppDatabase;
import com.example.sowetomarketplace.data.local.DemoOrderEntity;
import com.example.sowetomarketplace.data.local.OrderItemEntity;
import com.example.sowetomarketplace.data.local.ProductEntity;
import com.example.sowetomarketplace.data.model.Product;
import com.example.sowetomarketplace.data.model.UserSession;
import com.example.sowetomarketplace.ui.orders.OrderHistoryActivity;
import com.example.sowetomarketplace.ui.product.ProductDetailActivity;
import com.example.sowetomarketplace.data.repo.CartRepository;
import com.example.sowetomarketplace.data.repo.CheckoutRepository;
import com.example.sowetomarketplace.data.repo.OrderRepository;
import com.example.sowetomarketplace.data.repo.RepositoryResult;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import java.util.Arrays;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class) @Config(sdk=34)
public class OrderTrackingTest {
    private AppDatabase db;
    @Before public void setup() throws Exception {
        awaitDatabase();
        AppDatabase.resetForTests();
        // The repository caches a DAO; bind it to this test's fresh database.
        com.example.sowetomarketplace.data.repo.MarketRepository.resetForTests();
        RuntimeEnvironment.getApplication().deleteDatabase("soweto_market_database");
        db = AppDatabase.getDatabase(RuntimeEnvironment.getApplication());
        UserSession.get().loginAsSeller("Vendor", "vendor@tracking.test", "Tracking store");
    }
    @After public void cleanup() throws Exception { awaitDatabase(); UserSession.get().logout(); AppDatabase.resetForTests(); }

    @Test public void advancingVendorItemUpdatesCustomerVisibleOrderStatus() throws Exception {
        String vendor = UserSession.get().getAccountId();
        AppDatabase.databaseWriteExecutor.execute(() -> {
            db.orderDao().insert(new DemoOrderEntity("tracking-order", "buyer", "PICKUP", "", 50, 1, 1));
            db.orderDao().insertItems(Arrays.asList(new OrderItemEntity("tracking-item", "tracking-order", "p", vendor, "Bowl", 5000, 1, "PLACED")));
        });
        awaitDatabase();
        OrderHistoryActivity activity = Robolectric.buildActivity(OrderHistoryActivity.class).setup().get();
        Button advance = awaitButton(activity, "Mark accepted");
        advance.performClick();
        awaitDatabase();
        final String[] status = new String[1];
        AppDatabase.databaseWriteExecutor.execute(() -> status[0] = db.orderDao().ordersSync("buyer").get(0).status);
        awaitDatabase();
        assertEquals("Customer tracking must advance with its only item", "ACCEPTED", status[0]);
    }

    @Test public void receiptTracksOrder() throws Exception {
        String vendor = UserSession.get().getAccountId();
        String buyer = "legacy-customer-buyer@tracking.test";
        String reference = "receipt-order-12345";
        AppDatabase.databaseWriteExecutor.execute(() -> {
            db.orderDao().insert(new DemoOrderEntity(reference, buyer, "DELIVERY", "Market Road",
                    "", "MOBILE_MONEY_SIMULATED", 5000, 2500, 7500, 2, 1, "PLACED"));
            db.orderDao().insertItems(Arrays.asList(new OrderItemEntity(
                    "receipt-item", reference, "p", vendor, "Tomatoes", 2500, 2, "PLACED")));
            db.orderDao().insert(new DemoOrderEntity("other-order", "other-buyer", "PICKUP",
                    "", 10, 1, 1));
        });
        awaitDatabase();
        assertTrue(advance("receipt-item").isSuccess());
        UserSession.get().loginAsCustomer("Buyer", "buyer@tracking.test");

        OrderHistoryActivity history = Robolectric.buildActivity(OrderHistoryActivity.class).setup().get();
        awaitButton(history, "View receipt & tracking").performClick();
        Intent receipt = shadowOf(history).getNextStartedActivity();
        assertNotNull(receipt);
        OrderHistoryActivity detail = Robolectric.buildActivity(OrderHistoryActivity.class, receipt).setup().get();
        await(() -> allText(detail.findViewById(android.R.id.content)).contains("Tomatoes"));
        String visible = allText(detail.findViewById(android.R.id.content));
        assertTrue(visible.contains(reference));
        assertTrue(visible.contains("accepted"));
        assertTrue(visible.contains("Simulated Mobile Money"));
        assertTrue(visible.contains("Delivery fee: ZMW 25.00"));
        assertTrue(visible.contains("Total: ZMW 75.00"));
        assertFalse(visible.contains("other-order"));
    }

    @Test public void buyDemoListing() throws Exception {
        UserSession.get().loginAsCustomer("Buyer", "buyer@tracking.test");
        String buyer = UserSession.get().getAccountId();
        Product basket = new Product("demo-basket", "Woven Grass Basket", "Demo basket",
                "Home", 310, "ZMW", "", "Southern Weavers", "", 0, 0, false);
        AppDatabase.databaseWriteExecutor.execute(() -> db.productDao().insert(ProductEntity.fromDomain(basket)));
        CartRepository.init(RuntimeEnvironment.getApplication());
        CartRepository.get().loadForAccount(buyer);
        awaitDatabase();
        Intent detail = new Intent().putExtra(ProductDetailActivity.EXTRA_PRODUCT_ID, basket.id);
        ProductDetailActivity product = Robolectric.buildActivity(ProductDetailActivity.class, detail).setup().get();
        Button add = product.findViewById(R.id.buttonDetailAddToCart);
        await(add::isEnabled);
        assertEquals("Add to cart", add.getText().toString());
        add.performClick();
        assertEquals(1, CartRepository.get().getTotalItemCount());

        AtomicReference<RepositoryResult<DemoOrderEntity>> placed = new AtomicReference<>();
        new CheckoutRepository(db).placeOrder(new CheckoutRepository.Request(
                buyer, "PICKUP", "", "", "CASH_SIMULATED"), placed::set);
        await(() -> placed.get() != null);
        assertTrue(placed.get().message, placed.get().isSuccess());
        assertEquals(31000, placed.get().value.totalMinor);

        Intent receipt = OrderHistoryActivity.receiptIntent(product, placed.get().value.orderId);
        OrderHistoryActivity tracking = Robolectric.buildActivity(OrderHistoryActivity.class, receipt).setup().get();
        awaitButton(tracking, "Simulate accepted").performClick();
        awaitButton(tracking, "Simulate ready").performClick();
        awaitButton(tracking, "Simulate completed").performClick();
        await(() -> allText(tracking.findViewById(android.R.id.content)).contains("Status: completed"));
    }

    @Test public void aggregateWaitsForEveryVendorItemBeforeAdvancing() throws Exception {
        String vendor = UserSession.get().getAccountId();
        AppDatabase.databaseWriteExecutor.execute(() -> {
            db.orderDao().insert(new DemoOrderEntity("multi-order", "buyer", "PICKUP", "", 100, 2, 1));
            db.orderDao().insertItems(Arrays.asList(
                new OrderItemEntity("my-item", "multi-order", "p", vendor, "Bowl", 5000, 1, "PLACED"),
                new OrderItemEntity("other-item", "multi-order", "q", "other-vendor", "Bag", 5000, 1, "PLACED")));
        });
        awaitDatabase();
        assertTrue(advance("my-item").isSuccess());
        final String[] status = new String[1];
        AppDatabase.databaseWriteExecutor.execute(() -> status[0] = db.orderDao().orderById("multi-order").status);
        awaitDatabase();
        assertEquals("PLACED", status[0]);
        assertEquals(RepositoryResult.Code.ROLE_MISMATCH, advance("other-item").code);
    }

    @Test public void vendorProgressFollowsAllStagesAndCannotAdvanceCompleted() throws Exception {
        String vendor = UserSession.get().getAccountId();
        AppDatabase.databaseWriteExecutor.execute(() -> {
            db.orderDao().insert(new DemoOrderEntity("stages-order", "buyer", "PICKUP", "", 50, 1, 1));
            db.orderDao().insertItems(Arrays.asList(new OrderItemEntity("stages-item", "stages-order", "p", vendor, "Bowl", 5000, 1, "PLACED")));
        });
        awaitDatabase();
        for (String expected : Arrays.asList("ACCEPTED", "READY", "COMPLETED")) {
            assertTrue(advance("stages-item").isSuccess());
            final String[] status = new String[1];
            AppDatabase.databaseWriteExecutor.execute(() -> status[0] = db.orderDao().orderById("stages-order").status);
            awaitDatabase(); assertEquals(expected,status[0]);
        }
        assertEquals(RepositoryResult.Code.VALIDATION,advance("stages-item").code);
    }

    @Test public void customerSeesOnlyOwnItemsAndCannotAdvanceThem() throws Exception {
        String vendor = UserSession.get().getAccountId();
        AppDatabase.databaseWriteExecutor.execute(() -> {
            db.orderDao().insert(new DemoOrderEntity("mine-order", "legacy-customer-buyer@tracking.test", "PICKUP", "", 50, 1, 1));
            db.orderDao().insert(new DemoOrderEntity("private-order", "another-customer", "PICKUP", "", 50, 1, 1));
            db.orderDao().insertItems(Arrays.asList(
                new OrderItemEntity("mine-item", "mine-order", "p", vendor, "My bowl", 5000, 1, "COMPLETED"),
                new OrderItemEntity("private-item", "private-order", "q", vendor, "Private bowl", 5000, 1, "PLACED")));
        });
        awaitDatabase(); UserSession.get().loginAsCustomer("Buyer","buyer@tracking.test");
        OrderRepository repository = new OrderRepository(db);
        androidx.lifecycle.LiveData<java.util.List<OrderItemEntity>> live=repository.customerItems(UserSession.get().getAccountId());
        androidx.lifecycle.Observer<java.util.List<OrderItemEntity>> observer=ignored -> {};
        live.observeForever(observer);
        await(() -> live.getValue()!=null && live.getValue().size()==1);
        assertEquals(1,live.getValue().size());assertEquals("mine-item",live.getValue().get(0).orderItemId);
        live.removeObserver(observer);
        assertEquals(RepositoryResult.Code.ROLE_MISMATCH,advance("mine-item").code);
    }

    @Test public void completedCustomerItemOffersReviewEntry() throws Exception {
        String vendor=UserSession.get().getAccountId();
        AppDatabase.databaseWriteExecutor.execute(() -> {
            db.orderDao().insert(new DemoOrderEntity("review-order", "legacy-customer-buyer@tracking.test", "PICKUP", "", 50, 1, 1));
            db.orderDao().insertItems(Arrays.asList(new OrderItemEntity("review-item", "review-order", "p", vendor, "Bowl", 5000, 1, "COMPLETED")));
        });
        awaitDatabase();UserSession.get().loginAsCustomer("Buyer","buyer@tracking.test");
        OrderHistoryActivity activity=Robolectric.buildActivity(OrderHistoryActivity.class).setup().get();
        assertNotNull(awaitButton(activity,"Leave a review"));
    }

    @Test public void vendorSeesFulfillmentInstructionsOnlyForOwnOrders() throws Exception {
        String vendor=UserSession.get().getAccountId();
        AppDatabase.databaseWriteExecutor.execute(() -> {
            db.orderDao().insert(new DemoOrderEntity("delivery-order", "buyer", "DELIVERY", "123 Market Road", "Leave at gate", "CASH_SIMULATED", 5000, 2500, 7500, 1, 1, "PLACED"));
            db.orderDao().insert(new DemoOrderEntity("private-delivery", "other-buyer", "DELIVERY", "Private Road", "Secret note", "CASH_SIMULATED", 5000, 2500, 7500, 1, 1, "PLACED"));
            db.orderDao().insertItems(Arrays.asList(
                new OrderItemEntity("delivery-item", "delivery-order", "p", vendor, "Bowl", 5000, 1, "PLACED"),
                new OrderItemEntity("private-delivery-item", "private-delivery", "q", "other-vendor", "Bag", 5000, 1, "PLACED")));
        });
        awaitDatabase();
        OrderHistoryActivity activity=Robolectric.buildActivity(OrderHistoryActivity.class).setup().get();
        await(() -> allText(activity.findViewById(android.R.id.content)).contains("123 Market Road"));
        String visible=allText(activity.findViewById(android.R.id.content));
        assertTrue(visible.contains("Leave at gate")); assertFalse(visible.contains("Private Road")); assertFalse(visible.contains("Secret note"));
        AtomicBoolean answered=new AtomicBoolean();
        AtomicReference<OrderRepository.VendorFulfillment> privateValue=new AtomicReference<>();
        new OrderRepository(db).vendorFulfillment("private-delivery",value -> {privateValue.set(value);answered.set(true);});
        await(answered::get);assertNull(privateValue.get());
    }
    private String allText(View view) {
        StringBuilder result=new StringBuilder();
        if(view instanceof TextView)result.append(((TextView)view).getText()).append(' ');
        if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int i=0;i<group.getChildCount();i++)result.append(allText(group.getChildAt(i)));}
        return result.toString();
    }

    private RepositoryResult<Boolean> advance(String itemId) throws Exception {
        AtomicReference<RepositoryResult<Boolean>> result=new AtomicReference<>();
        new OrderRepository(db).advanceItem(itemId,result::set);
        await(() -> result.get()!=null);return result.get();
    }
    private void await(BooleanSupplier condition) throws Exception {
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(5);
        while(!condition.getAsBoolean() && System.nanoTime()<deadline){shadowOf(Looper.getMainLooper()).idle();Thread.sleep(15);}
        assertTrue("Expected asynchronous update",condition.getAsBoolean());
    }

    private Button awaitButton(OrderHistoryActivity activity, String label) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        Button button;
        do {
            shadowOf(Looper.getMainLooper()).idle();
            button = findButton(activity.findViewById(android.R.id.content), label);
            if (button != null) return button;
            Thread.sleep(15);
        } while (System.nanoTime() < deadline);
        fail("Missing action " + label); return null;
    }
    private Button findButton(View view, String text) {
        if (view instanceof Button && text.equalsIgnoreCase(((Button)view).getText().toString())) return (Button)view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup)view;
            for (int i=0; i<group.getChildCount(); i++) { Button child=findButton(group.getChildAt(i),text); if(child!=null)return child; }
        }
        return null;
    }
    private void awaitDatabase() throws Exception {
        CountDownLatch latch=new CountDownLatch(1); AppDatabase.databaseWriteExecutor.execute(latch::countDown);
        assertTrue(latch.await(5, TimeUnit.SECONDS)); shadowOf(Looper.getMainLooper()).idle();
    }
}
