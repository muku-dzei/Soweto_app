package com.example.sowetomarketplace;

import android.app.Dialog;
import android.content.Context;
import android.os.Looper;
import android.view.View;
import android.widget.EditText;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;
import androidx.recyclerview.widget.RecyclerView;
import androidx.room.Room;
import com.example.sowetomarketplace.data.local.*;
import com.example.sowetomarketplace.data.model.*;
import com.example.sowetomarketplace.data.repo.*;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import org.junit.Test;
import org.junit.Before;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;
import java.util.List;
import java.util.function.BooleanSupplier;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class FeatureIntegrationTest {
    @Before public void isolateApplicationSingletons() throws Exception {
        // Robolectric reuses the SDK sandbox; discard app singletons between cases.
        java.lang.reflect.Field database = AppDatabase.class.getDeclaredField("INSTANCE");
        database.setAccessible(true);
        AppDatabase previous = (AppDatabase) database.get(null);
        if (previous != null) previous.close();
        database.set(null, null);
        java.lang.reflect.Field repository = MarketRepository.class.getDeclaredField("INSTANCE");
        repository.setAccessible(true); repository.set(null, null);
        RuntimeEnvironment.getApplication().deleteDatabase("soweto_market_database");
        UserSession.get().logout();
        CartRepository.get().clearCart();
    }

    private Product product(String id, String category, double price, String seller) {
        return new Product(id, "Integration bowl", "Handcrafted wooden bowl", category, price,
                "ZMW", "", seller, null, 2, 1, true, 6, 22);
    }

    private void await(BooleanSupplier condition) throws Exception {
        long deadline = System.nanoTime() + 10_000_000_000L;
        while (!condition.getAsBoolean() && System.nanoTime() < deadline) {
            shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(20);
        }
        assertTrue("Expected asynchronous update", condition.getAsBoolean());
    }

    @Test public void persistencePreservesStoreHoursAcrossReopen() {
        Context context = RuntimeEnvironment.getApplication();
        AppDatabase db = Room.databaseBuilder(context, AppDatabase.class, "roundtrip-test")
                .allowMainThreadQueries().build();
        db.productDao().insert(ProductEntity.fromDomain(product("hours", "Home & Decor", 90, "My Store")));
        db.close();
        db = Room.databaseBuilder(context, AppDatabase.class, "roundtrip-test")
                .allowMainThreadQueries().build();
        Product restored = db.productDao().getAllProductsSync().get(0).toDomain();
        assertEquals(6, restored.openingHour);
        assertEquals(22, restored.closingHour);
        assertEquals(90, restored.price, 0);
        db.close();
    }

    @Test public void cartPublishesImmutableQuantitySnapshots() {
        CartRepository cart = CartRepository.get();
        cart.addToCart(product("cart-snapshot", "Food", 25, "Chileshe Farms"));
        List<CartItem> firstSnapshot = cart.getCartItems().getValue();
        assertNotNull(firstSnapshot);
        assertEquals(1, firstSnapshot.get(0).quantity);

        cart.updateQuantity(firstSnapshot.get(0), 1);

        assertEquals("Old snapshots must not mutate under DiffUtil", 1, firstSnapshot.get(0).quantity);
        assertEquals(2, cart.getCartItems().getValue().get(0).quantity);
    }

    @Test public void aiListingsReachLiveFeedAndSearch() throws Exception {
        MarketRepository.init(RuntimeEnvironment.getApplication());
        MarketRepository repo = MarketRepository.get();
        LiveData<List<Product>> feed = repo.feed();
        Observer<List<Product>> observer = value -> {};
        feed.observeForever(observer);
        repo.addProduct(product("ai-listing", "Home & Decor", 90, "My Store"));
        await(() -> feed.getValue() != null && feed.getValue().stream().anyMatch(p -> p.id.equals("ai-listing")));
        LiveData<List<Product>> results = repo.searchNaturalLanguage("wooden bowl under 100 ZMW");
        results.observeForever(observer);
        await(() -> results.getValue() != null);
        assertTrue(results.getValue().stream().anyMatch(p -> p.id.equals("ai-listing")));
        assertTrue(results.getValue().stream().allMatch(p -> p.price <= 100));
        feed.removeObserver(observer); results.removeObserver(observer);
    }

    @Test public void sellerInventoryDoesNotIncludeOtherStores() throws Exception {
        MarketRepository.init(RuntimeEnvironment.getApplication());
        MarketRepository repo = MarketRepository.get();
        repo.addProduct(product("mine", "Fashion", 40, "My Store"));
        repo.addProduct(product("theirs", "Fashion", 50, "Other Store"));
        LiveData<List<Product>> shelf = repo.sellerProducts("My Store");
        Observer<List<Product>> observer = value -> {};
        shelf.observeForever(observer);
        await(() -> shelf.getValue() != null && shelf.getValue().stream().anyMatch(p -> p.id.equals("mine")));
        assertEquals(1, shelf.getValue().size());
        assertEquals("mine", shelf.getValue().get(0).id);
        shelf.removeObserver(observer);
    }

    @Test public void sellerCanSignInWithStoreName() {
        android.content.Intent intent = new android.content.Intent(RuntimeEnvironment.getApplication(),
                com.example.sowetomarketplace.ui.login.LoginActivity.class);
        com.example.sowetomarketplace.auth.RoleContract.putRole(intent, UserSession.UserRole.SELLER);
        com.example.sowetomarketplace.ui.login.LoginActivity login = Robolectric.buildActivity(
                com.example.sowetomarketplace.ui.login.LoginActivity.class, intent).setup().get();
        ((EditText) login.findViewById(R.id.etEmail)).setText("seller@example.com");
        ((EditText) login.findViewById(R.id.etPassword)).setText("test-password");
        ((EditText) login.findViewById(R.id.etExtraField)).setText("My Store");
        login.findViewById(R.id.btnSignIn).performClick();
        assertTrue(UserSession.get().isSeller());
        assertEquals("My Store", UserSession.get().getStoreName());
        assertEquals(MainActivity.class.getName(), shadowOf(login).getNextStartedActivity().getComponent().getClassName());
    }

    @Test public void homeKeepsCartTrendsAiAndProfileRoutes() throws Exception {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        BottomNavigationView nav = activity.findViewById(R.id.bottomNav);
        nav.setSelectedItemId(R.id.tab_trends);
        RecyclerView products = activity.findViewById(R.id.productList);
        await(() -> products.getAdapter().getItemCount() > 0);
        nav.setSelectedItemId(R.id.tab_ask);
        Dialog ai = ShadowDialog.getLatestDialog();
        assertNotNull(ai.findViewById(R.id.editPrompt));
        ai.dismiss();
        nav.setSelectedItemId(R.id.tab_sell);
        Dialog sell = ShadowDialog.getLatestDialog();
        assertNotNull(sell.findViewById(R.id.textPriceAdvice));
        sell.dismiss();
        nav.setSelectedItemId(R.id.tab_profile);
        assertEquals(ProfileActivity.class.getName(), shadowOf(activity).getNextStartedActivity().getComponent().getClassName());
        activity.findViewById(R.id.fabCart).performClick();
        assertEquals("com.example.sowetomarketplace.ui.cart.CartActivity",
                shadowOf(activity).getNextStartedActivity().getComponent().getClassName());
    }

    @Test public void profileKeepsPhotoListingFlow() {
        ProfileActivity profile = Robolectric.buildActivity(ProfileActivity.class).setup().get();
        profile.findViewById(R.id.btnNewListing).performClick();
        profile.getSupportFragmentManager().executePendingTransactions();
        Dialog listing = ShadowDialog.getLatestDialog();
        assertNotNull(listing.findViewById(R.id.btnCapturePhoto));
        assertNotNull(listing.findViewById(R.id.btnPickGallery));
        listing.dismiss();
    }

    @Test public void photoListingBelongsToSignedInSeller() throws Exception {
        MarketRepository.init(RuntimeEnvironment.getApplication());
        UserSession.get().loginAsSeller("Seller", "seller@example.test", "My Store");
        ProfileActivity profile = Robolectric.buildActivity(ProfileActivity.class).setup().get();
        profile.findViewById(R.id.btnNewListing).performClick();
        profile.getSupportFragmentManager().executePendingTransactions();
        Dialog listing = ShadowDialog.getLatestDialog();
        ((EditText) listing.findViewById(R.id.inputTitle)).setText("My camera listing");
        ((EditText) listing.findViewById(R.id.inputDescription)).setText("Handmade bowl");
        ((EditText) listing.findViewById(R.id.inputPrice)).setText("90");
        listing.findViewById(R.id.btnSubmit).performClick();
        LiveData<List<Product>> shelf = MarketRepository.get().sellerProducts("My Store");
        Observer<List<Product>> observer = value -> {};
        shelf.observeForever(observer);
        await(() -> shelf.getValue() != null && shelf.getValue().stream().anyMatch(p -> p.title.equals("My camera listing")));
        assertTrue(shelf.getValue().stream().allMatch(p -> p.sellerName.equals("My Store")));
        shelf.removeObserver(observer);
    }

    @Test public void cameraUsesAppOwnedFileWithoutStoragePermission() {
        ProfileActivity profile = Robolectric.buildActivity(ProfileActivity.class).setup().get();
        profile.findViewById(R.id.btnNewListing).performClick();
        profile.getSupportFragmentManager().executePendingTransactions();
        ShadowDialog.getLatestDialog().findViewById(R.id.btnCapturePhoto).performClick();
        android.content.Intent capture = shadowOf(profile).getNextStartedActivityForResult().intent;
        android.net.Uri output = capture.getParcelableExtra(android.provider.MediaStore.EXTRA_OUTPUT);
        assertEquals("com.example.sowetomarketplace.files", output.getAuthority());
        assertEquals(android.provider.MediaStore.ACTION_IMAGE_CAPTURE, capture.getAction());
    }

    @Test public void aiListingRejectsInvalidPrice() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        ((BottomNavigationView) activity.findViewById(R.id.bottomNav)).setSelectedItemId(R.id.tab_sell);
        Dialog listing = ShadowDialog.getLatestDialog();
        ((EditText) listing.findViewById(R.id.editTitle)).setText("Negative price");
        EditText price = listing.findViewById(R.id.editPrice);
        price.setText("-50");
        listing.findViewById(R.id.buttonPublish).performClick();
        assertNotNull(price.getError());
        assertTrue(listing.isShowing());
    }

    @Test public void aiCategoryTracksEditedTitle() throws Exception {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        ((BottomNavigationView) activity.findViewById(R.id.bottomNav)).setSelectedItemId(R.id.tab_sell);
        Dialog listing = ShadowDialog.getLatestDialog();
        ((EditText) listing.findViewById(R.id.editTitle)).setText("Laptop charger");
        android.widget.TextView prediction = listing.findViewById(R.id.textAiCategory);
        await(() -> prediction.getText().toString().contains("Electronics"));
        listing.findViewById(R.id.chipHome).performClick();
        ((EditText) listing.findViewById(R.id.editTitle)).setText("Fashion shirt");
        shadowOf(Looper.getMainLooper()).idle();
        assertTrue(prediction.getText().toString().contains("Home & Decor"));
        assertTrue(prediction.getText().toString().contains("Human Override"));
    }

    @Test public void sellerLoginCannotSwitchRoleInsideForm() {
        android.content.Intent intent = new android.content.Intent(RuntimeEnvironment.getApplication(),
                com.example.sowetomarketplace.ui.login.LoginActivity.class);
        com.example.sowetomarketplace.auth.RoleContract.putRole(intent, UserSession.UserRole.SELLER);
        com.example.sowetomarketplace.ui.login.LoginActivity login = Robolectric.buildActivity(
                com.example.sowetomarketplace.ui.login.LoginActivity.class, intent).setup().get();
        ((EditText) login.findViewById(R.id.etEmail)).setText("seller@example.com");
        ((EditText) login.findViewById(R.id.etPassword)).setText("test-password");
        ((EditText) login.findViewById(R.id.etExtraField)).setText("My Store");
        login.findViewById(R.id.btnSignIn).performClick();
        assertTrue(UserSession.get().isSeller());
    }

    @Test public void fashionListingsAreIncludedByClothingFilter() throws Exception {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        LiveData<List<Product>> feed = MarketRepository.get().feed();
        Observer<List<Product>> observer = value -> {};
        feed.observeForever(observer);
        await(() -> feed.getValue() != null && feed.getValue().size() >= 9);
        MarketRepository.get().addProduct(product("fashion", "Fashion", 40, "My Store"));
        await(() -> feed.getValue().stream().anyMatch(p -> p.id.equals("fashion")));
        activity.findViewById(R.id.category_clothing).performClick();
        RecyclerView list = activity.findViewById(R.id.productList);
        assertEquals(4, list.getAdapter().getItemCount());
        feed.removeObserver(observer);
    }

    @Test public void textSearchRemainsAppliedAfterCatalogUpdates() throws Exception {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        LiveData<List<Product>> feed = MarketRepository.get().feed();
        Observer<List<Product>> observer = value -> {};
        feed.observeForever(observer);
        await(() -> feed.getValue() != null && feed.getValue().size() >= 9);
        ((EditText) activity.findViewById(R.id.etSearchBox)).setText("Unique listing");
        MarketRepository.get().addProduct(new Product("unique", "Unique listing", "test", "Home & Decor", 20, "ZMW", "", "My Store", null, 0, 0, true));
        await(() -> feed.getValue().stream().anyMatch(p -> p.id.equals("unique")));
        RecyclerView list = activity.findViewById(R.id.productList);
        assertEquals(1, list.getAdapter().getItemCount());
        feed.removeObserver(observer);
    }

    @Test public void migrationKeepsExistingListings() {
        Context context = RuntimeEnvironment.getApplication();
        android.database.sqlite.SQLiteDatabase old = context.openOrCreateDatabase("migration-test", 0, null);
        old.execSQL("CREATE TABLE products (id TEXT NOT NULL PRIMARY KEY, title TEXT, description TEXT, category TEXT, price REAL NOT NULL, currency TEXT, imageUrl TEXT, sellerName TEXT, sellerAvatarUrl TEXT, likes INTEGER NOT NULL, comments INTEGER NOT NULL, aiTagged INTEGER NOT NULL)");
        old.execSQL("INSERT INTO products VALUES ('old', 'Old listing', 'Before merge', 'Fashion', 80, 'ZMW', '', 'My Store', NULL, 1, 0, 1)");
        old.setVersion(1); old.close();
        AppDatabase migrated = Room.databaseBuilder(context, AppDatabase.class, "migration-test")
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3).allowMainThreadQueries().build();
        Product restored = migrated.productDao().getAllProductsSync().get(0).toDomain();
        assertEquals("old", restored.id);
        assertEquals(80, restored.price, 0);
        assertEquals(8, restored.openingHour);
        assertEquals(17, restored.closingHour);
        assertEquals(10, restored.stockQuantity);
        assertEquals("LIVE", restored.listingStatus);
        assertTrue(restored.pickupEnabled);
        migrated.close();
    }

    @Test public void cartKeepsQuantityAndDeliveryCalculation() {
        CartRepository cart = CartRepository.get(); cart.clearCart();
        Product item = product("cart", "Home & Decor", 90, "My Store");
        cart.addToCart(item); cart.addToCart(item);
        assertEquals(2, cart.getTotalItemCount());
        assertEquals(205, cart.getTotalAmount(), 0);
        cart.updateQuantity(cart.getCartItems().getValue().get(0), -2);
        assertEquals(0, cart.getTotalAmount(), 0);
    }
}
