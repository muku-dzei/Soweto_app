package com.example.sowetomarketplace;

import static org.junit.Assert.*;

import android.database.Cursor;

import androidx.room.Room;

import com.example.sowetomarketplace.data.local.AppDatabase;
import com.example.sowetomarketplace.data.local.AddressEntity;
import com.example.sowetomarketplace.data.local.DemoOrderEntity;
import com.example.sowetomarketplace.data.local.FavoriteEntity;
import com.example.sowetomarketplace.data.local.ProductEntity;
import com.example.sowetomarketplace.data.model.Product;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.HashSet;
import java.util.Set;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LocalMarketplaceStateTest {
    private AppDatabase db;

    @Before public void openDatabase() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase.class)
                .allowMainThreadQueries().build();
    }

    @After public void closeDatabase() {
        db.close();
    }

    @Test public void databaseContainsFunctionalCustomerAndOrderTables() {
        Set<String> tables = new HashSet<>();
        try (Cursor cursor = db.getOpenHelper().getReadableDatabase().query(
                "SELECT name FROM sqlite_master WHERE type='table'")) {
            while (cursor.moveToNext()) tables.add(cursor.getString(0));
        }
        assertTrue(tables.contains("favorites"));
        assertTrue(tables.contains("addresses"));
        assertTrue(tables.contains("demo_orders"));
    }

    @Test public void databaseContainsCompleteLocalPrototypeSchema() {
        Set<String> tables = new HashSet<>();
        try (Cursor cursor = db.getOpenHelper().getReadableDatabase().query(
                "SELECT name FROM sqlite_master WHERE type='table'")) {
            while (cursor.moveToNext()) tables.add(cursor.getString(0));
        }
        assertTrue(tables.contains("accounts"));
        assertTrue(tables.contains("persisted_cart"));
        assertTrue(tables.contains("order_items"));

        Set<String> productColumns = columns("products");
        assertTrue(productColumns.contains("sellerAccountId"));
        assertTrue(productColumns.contains("updatedAt"));

        Set<String> orderColumns = columns("demo_orders");
        assertTrue(orderColumns.contains("customerAccountId"));
        assertTrue(orderColumns.contains("subtotalMinor"));
        assertTrue(orderColumns.contains("totalMinor"));
        assertTrue(orderColumns.contains("paymentMethod"));
    }

    private Set<String> columns(String table) {
        Set<String> columns = new HashSet<>();
        try (Cursor cursor = db.getOpenHelper().getReadableDatabase().query("PRAGMA table_info(" + table + ")")) {
            while (cursor.moveToNext()) columns.add(cursor.getString(cursor.getColumnIndexOrThrow("name")));
        }
        return columns;
    }

    @Test public void productSchemaContainsDraftStockAndFulfillmentState() {
        Set<String> columns = new HashSet<>();
        try (Cursor cursor = db.getOpenHelper().getReadableDatabase().query("PRAGMA table_info(products)")) {
            while (cursor.moveToNext()) columns.add(cursor.getString(cursor.getColumnIndexOrThrow("name")));
        }
        assertTrue(columns.contains("stockQuantity"));
        assertTrue(columns.contains("listingStatus"));
        assertTrue(columns.contains("pickupEnabled"));
        assertTrue(columns.contains("deliveryEnabled"));
        assertTrue(columns.contains("isDraft"));
    }

    @Test public void localCustomerListingAndOrderStateRoundTrips() {
        db.customerDao().saveFavorite(new FavoriteEntity("buyer@example.com", "p1", 10));
        assertNotNull(db.customerDao().favorite("buyer@example.com", "p1"));

        db.customerDao().saveAddress(new AddressEntity("buyer@example.com", "Home", "1234 Maphala Street"));
        assertEquals("1234 Maphala Street", db.customerDao().addressSync("buyer@example.com").addressLine);

        db.orderDao().insert(new DemoOrderEntity("DEMO-1", "buyer@example.com", "PICKUP",
                "Call on arrival", 240, 1, 20));
        assertEquals(1, db.orderDao().ordersSync("buyer@example.com").size());

        Product product = new Product("draft-1", "Basket", "Local craft", "Home & Decor", 240,
                "ZMW", "", "Naledi Studio", "", 0, 0, false);
        product.isDraft = true;
        product.listingStatus = "DRAFT";
        product.stockQuantity = 3;
        db.productDao().insert(ProductEntity.fromDomain(product));
        Product restored = db.productDao().getAllProductsSync().get(0).toDomain();
        assertTrue(restored.isDraft);
        assertEquals("DRAFT", restored.listingStatus);
        assertEquals(3, restored.stockQuantity);
    }
}
