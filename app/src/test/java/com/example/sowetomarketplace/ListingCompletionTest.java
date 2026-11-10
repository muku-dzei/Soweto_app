package com.example.sowetomarketplace;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.content.Intent;
import android.os.Looper;
import android.widget.EditText;
import android.widget.CheckBox;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;
import com.example.sowetomarketplace.data.local.AppDatabase;
import com.example.sowetomarketplace.data.local.ProductEntity;
import com.example.sowetomarketplace.data.model.Product;
import com.example.sowetomarketplace.data.model.UserSession;
import com.example.sowetomarketplace.data.repo.MarketRepository;
import com.example.sowetomarketplace.ui.listing.NewListingActivity;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class) @Config(sdk = 34)
public class ListingCompletionTest {
    @Before public void isolate() throws Exception {
        AppDatabase.databaseWriteExecutor.submit(() -> {}).get(5, TimeUnit.SECONDS);
        MarketRepository.resetForTests(); AppDatabase.resetForTests();
        RuntimeEnvironment.getApplication().deleteDatabase("soweto_market_database");
        UserSession.get().loginAsSeller("Maker", "maker@example.test", "Maker Store");
        MarketRepository.init(RuntimeEnvironment.getApplication());
    }

    @Test public void resumeDraftLoadsAllFieldsAndPublishesSameId() throws Exception {
        Product draft = new Product("saved-draft", "Original bowl", "Saved description", "Home & Decor", 90,
                "ZMW", "content://kept-photo", "Maker Store", "avatar", 5, 2, false, 6, 21);
        draft.sellerAccountId = UserSession.get().getAccountId(); draft.isDraft = true;
        draft.listingStatus = "DRAFT"; draft.stockQuantity = 7; draft.pickupEnabled = false;
        draft.deliveryEnabled = true; draft.sellerLocation = "Stall 17"; draft.priceUnit = "bag";
        AppDatabase db = AppDatabase.getDatabase(RuntimeEnvironment.getApplication());
        AppDatabase.databaseWriteExecutor.submit(() -> db.productDao().insert(ProductEntity.fromDomain(draft))).get(5, TimeUnit.SECONDS);
        Intent intent = new Intent(RuntimeEnvironment.getApplication(), NewListingActivity.class).putExtra("product_id", draft.id);
        NewListingActivity screen = Robolectric.buildActivity(NewListingActivity.class, intent).setup().get();
        await(() -> ((EditText)screen.findViewById(R.id.editListingTitle)).getText().toString().equals("Original bowl"));
        assertEquals("Saved description", ((EditText)screen.findViewById(R.id.editListingDescription)).getText().toString());
        assertEquals("7", ((EditText)screen.findViewById(R.id.editListingStock)).getText().toString());
        assertFalse(((CheckBox)screen.findViewById(R.id.checkPickup)).isChecked());
        ((EditText)screen.findViewById(R.id.editListingTitle)).setText("Updated bowl");
        screen.findViewById(R.id.buttonPublishListing).performClick();
        LiveData<List<Product>> owned = MarketRepository.get().sellerProductsForAccount(UserSession.get().getAccountId());
        Observer<List<Product>> watcher = value -> {}; owned.observeForever(watcher);
        await(() -> owned.getValue() != null && owned.getValue().stream().anyMatch(p -> p.title.equals("Updated bowl")));
        assertEquals(1, owned.getValue().size()); Product saved = owned.getValue().get(0);
        assertEquals("saved-draft", saved.id); assertFalse(saved.isDraft);
        assertEquals("content://kept-photo", saved.imageUrl); assertEquals("avatar", saved.sellerAvatarUrl);
        assertEquals(6, saved.openingHour); assertEquals(21, saved.closingHour);
        assertEquals("Stall 17", saved.sellerLocation); assertEquals(5, saved.likes); assertEquals("bag", saved.priceUnit);
        owned.removeObserver(watcher);
    }

    @Test public void staleLocalListingEditCannotRestoreStockAfterCheckout() throws Exception {
        UserSession session = UserSession.get();
        String sellerId = session.getAccountId();
        Product listing = new Product("stale-stock", "Tomatoes", "", "Food", 20,
                "ZMW", "", "Maker Store", "", 0, 0, false, 8, 17);
        listing.sellerAccountId = sellerId;
        listing.stockQuantity = 5;
        listing.updatedAt = 100;
        AppDatabase db = AppDatabase.getDatabase(RuntimeEnvironment.getApplication());
        AppDatabase.databaseWriteExecutor.submit(() -> {
            db.productDao().insert(ProductEntity.fromDomain(listing));
            db.cartDao().save(new com.example.sowetomarketplace.data.local.PersistedCartEntity("buyer", listing.id, 2, 100));
        }).get(5, TimeUnit.SECONDS);

        session.authenticate(new com.example.sowetomarketplace.data.local.AccountEntity(
                "buyer", "buyer@example.test", "Buyer", "CUSTOMER", null, "", "", 100));
        java.util.concurrent.atomic.AtomicReference<com.example.sowetomarketplace.data.repo.RepositoryResult<?>> order =
                new java.util.concurrent.atomic.AtomicReference<>();
        new com.example.sowetomarketplace.data.repo.CheckoutRepository(db).placeOrder(
                new com.example.sowetomarketplace.data.repo.CheckoutRepository.Request(
                        "buyer", "PICKUP", "", "", "CASH_SIMULATED"), order::set);
        await(() -> order.get() != null);
        assertTrue(order.get().message, order.get().isSuccess());

        session.loginAsSeller("Maker", "maker@example.test", "Maker Store");
        assertEquals(sellerId, session.getAccountId());
        java.util.concurrent.atomic.AtomicReference<com.example.sowetomarketplace.data.repo.RepositoryResult<Product>> saved =
                new java.util.concurrent.atomic.AtomicReference<>();
        MarketRepository.get().saveOwnedProduct(listing, sellerId, saved::set);
        await(() -> saved.get() != null);
        assertFalse(saved.get().isSuccess());
        assertEquals(3, (int) AppDatabase.databaseWriteExecutor.submit(
                () -> db.productDao().byId(listing.id).stockQuantity).get(5, TimeUnit.SECONDS));
    }

    @Test public void listingTextAndFulfilmentSurviveRecreation() {
        org.robolectric.android.controller.ActivityController<NewListingActivity> controller = Robolectric.buildActivity(NewListingActivity.class).setup();
        NewListingActivity first = controller.get();
        ((EditText)first.findViewById(R.id.editListingTitle)).setText("Basket");
        ((EditText)first.findViewById(R.id.editListingDescription)).setText("Woven locally");
        ((EditText)first.findViewById(R.id.editListingPrice)).setText("22.50");
        ((EditText)first.findViewById(R.id.editListingStock)).setText("4");
        ((CheckBox)first.findViewById(R.id.checkPickup)).setChecked(false);
        ((CheckBox)first.findViewById(R.id.checkDelivery)).setChecked(true);
        controller.recreate(); NewListingActivity restored = controller.get();
        assertEquals("Woven locally", ((EditText)restored.findViewById(R.id.editListingDescription)).getText().toString());
        assertEquals("22.50", ((EditText)restored.findViewById(R.id.editListingPrice)).getText().toString());
        assertEquals("4", ((EditText)restored.findViewById(R.id.editListingStock)).getText().toString());
        assertFalse(((CheckBox)restored.findViewById(R.id.checkPickup)).isChecked());
    }

    @Test public void resumeAnotherVendorsListingIsRejected() throws Exception {
        Product other = new Product("not-mine", "Private draft", "", "Home & Decor", 20, "ZMW", "", "Another store", "", 0, 0, false);
        other.sellerAccountId = "another-vendor"; other.isDraft = true; other.listingStatus = "DRAFT";
        AppDatabase db = AppDatabase.getDatabase(RuntimeEnvironment.getApplication());
        AppDatabase.databaseWriteExecutor.submit(() -> db.productDao().insert(ProductEntity.fromDomain(other))).get(5, TimeUnit.SECONDS);
        NewListingActivity screen = Robolectric.buildActivity(NewListingActivity.class,
                new Intent(RuntimeEnvironment.getApplication(), NewListingActivity.class).putExtra("product_id", other.id)).setup().get();
        await(screen::isFinishing);
    }

    @Test public void vendorShelfResumeActionKeepsSavedDraftIdentity() throws Exception {
        Product draft = new Product("shelf-draft", "Shelf basket", "", "Home & Decor", 25, "ZMW", "", "Maker Store", "", 0, 0, false);
        draft.sellerAccountId = UserSession.get().getAccountId(); draft.isDraft = true; draft.listingStatus = "DRAFT";
        AppDatabase db = AppDatabase.getDatabase(RuntimeEnvironment.getApplication());
        AppDatabase.databaseWriteExecutor.submit(() -> db.productDao().insert(ProductEntity.fromDomain(draft))).get(5, TimeUnit.SECONDS);
        ProfileActivity profile = Robolectric.buildActivity(ProfileActivity.class).setup().get();
        await(() -> ((android.widget.TextView)profile.findViewById(R.id.textShelfSummary)).getText().toString().startsWith("1 saved"));
        android.view.View resume = profile.findViewById(R.id.vendorListingContainer).findViewWithTag("edit:shelf-draft");
        assertNotNull("Each saved draft needs an actionable resume button", resume); resume.performClick();
        Intent opened = shadowOf(profile).getNextStartedActivity();
        assertEquals(NewListingActivity.class.getName(), opened.getComponent().getClassName());
        assertEquals("shelf-draft", opened.getStringExtra("product_id"));
    }

    private static void await(BooleanSupplier condition) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(6);
        while (!condition.getAsBoolean() && System.nanoTime() < deadline) { shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(15); }
        assertTrue("Expected asynchronous listing update", condition.getAsBoolean());
    }
}
