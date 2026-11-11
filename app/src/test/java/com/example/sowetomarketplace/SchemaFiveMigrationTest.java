package com.example.sowetomarketplace;

import static org.junit.Assert.*;

import android.content.Context;
import androidx.room.Room;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.sqlite.db.SupportSQLiteOpenHelper;
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory;
import com.example.sowetomarketplace.data.local.AccountEntity;
import com.example.sowetomarketplace.data.local.AppDatabase;
import com.example.sowetomarketplace.data.local.ProductEntity;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class) @Config(sdk = 34)
public class SchemaFiveMigrationTest {
    @Test public void versionFourMigrationPreservesAccountsOrdersCartAndListingData() {
        Context context = RuntimeEnvironment.getApplication();
        String name = "schema-five-migration";
        context.deleteDatabase(name);
        SupportSQLiteOpenHelper old = new FrameworkSQLiteOpenHelperFactory().create(
                SupportSQLiteOpenHelper.Configuration.builder(context).name(name)
                        .callback(new SupportSQLiteOpenHelper.Callback(4) {
                            @Override public void onCreate(SupportSQLiteDatabase db) {
                                db.execSQL("CREATE TABLE products (id TEXT NOT NULL PRIMARY KEY, title TEXT, description TEXT, category TEXT, price REAL NOT NULL, currency TEXT, imageUrl TEXT, sellerName TEXT, sellerAvatarUrl TEXT, likes INTEGER NOT NULL, comments INTEGER NOT NULL, aiTagged INTEGER NOT NULL)");
                                AppDatabase.MIGRATION_1_2.migrate(db);
                                AppDatabase.MIGRATION_2_3.migrate(db);
                                AppDatabase.MIGRATION_3_4.migrate(db);
                                db.execSQL("INSERT INTO accounts VALUES ('buyer','buyer@example.com','Buyer','CUSTOMER',NULL,'salt','hash',123)");
                                db.execSQL("INSERT INTO accounts VALUES ('seller','seller@example.com','Seller','SELLER','Store','salt2','hash2',124)");
                                db.execSQL("INSERT INTO products (id,title,price,likes,comments,aiTagged,sellerAccountId) VALUES ('maize','Fresh maize',25,0,0,0,'seller')");
                                db.execSQL("INSERT INTO demo_orders VALUES ('order','buyer','PICKUP',NULL,'note','SIMULATED',2500,0,2500,1,200,'COMPLETED')");
                                db.execSQL("INSERT INTO order_items VALUES ('item','order','maize','seller','Fresh maize',2500,1,'COMPLETED')");
                                db.execSQL("INSERT INTO persisted_cart VALUES ('buyer','maize',2,300)");
                                db.execSQL("INSERT INTO favorites VALUES ('buyer','maize',300)");
                                db.execSQL("INSERT INTO addresses VALUES ('buyer','Home','Market road')");
                            }
                            @Override public void onUpgrade(SupportSQLiteDatabase db, int from, int to) { throw new AssertionError(); }
                        }).build());
        old.getWritableDatabase(); old.close();
        AppDatabase migrated = Room.databaseBuilder(context, AppDatabase.class, name)
                .addMigrations(AppDatabase.MIGRATION_4_5, AppDatabase.MIGRATION_5_6).allowMainThreadQueries().build();
        try {
            assertEquals("hash", migrated.accountDao().byId("buyer").passwordHash);
            assertFalse(migrated.accountDao().byId("seller").verified);
            migrated.accountDao().insert(new AccountEntity("second-role", "buyer@example.com", "Buyer",
                    "SELLER", "Buyer Store", "vendor-salt", "vendor-hash", 125));
            assertEquals("buyer", migrated.accountDao().byEmailAndRole("buyer@example.com", "CUSTOMER").accountId);
            assertEquals("second-role", migrated.accountDao().byEmailAndRole("buyer@example.com", "SELLER").accountId);
            ProductEntity product = migrated.productDao().byId("maize");
            assertEquals("seller", product.sellerAccountId);
            assertEquals("piece", product.priceUnit);
            assertEquals("piece", product.toDomain().priceUnit);
            assertEquals("COMPLETED", migrated.orderDao().orderById("order").status);
            assertEquals("item", migrated.orderDao().completedCustomerItem("item", "buyer").orderItemId);
            assertNull(migrated.orderDao().completedCustomerItem("item", "seller"));
            assertEquals(1, migrated.cartDao().itemsSync("buyer").size());
            assertNotNull(migrated.customerDao().favorite("buyer", "maize"));
            assertEquals(8, migrated.categoryDao().allSync().size());
            assertNotNull(migrated.categoryDao().byName("Games"));
            assertTrue(migrated.reviewDao().allSync().isEmpty());
            assertTrue(migrated.activityEventDao().allSync().isEmpty());
        } finally { migrated.close(); context.deleteDatabase(name); }
    }
}
