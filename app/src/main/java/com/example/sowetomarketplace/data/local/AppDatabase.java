package com.example.sowetomarketplace.data.local;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.migration.Migration;
import com.example.sowetomarketplace.data.model.Product;
import androidx.room.RoomDatabase;
import androidx.sqlite.db.SupportSQLiteDatabase;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Database(entities = {ProductEntity.class, FavoriteEntity.class, AddressEntity.class,
        DemoOrderEntity.class, AccountEntity.class, PersistedCartEntity.class,
        OrderItemEntity.class, ReviewEntity.class, CategoryEntity.class, ActivityEventEntity.class}, version = 6, exportSchema = false)
public abstract class AppDatabase extends RoomDatabase {

    public abstract ProductDao productDao();
    public abstract CustomerDao customerDao();
    public abstract OrderDao orderDao();
    public abstract AccountDao accountDao();
    public abstract CartDao cartDao();
    public abstract ReviewDao reviewDao();
    public abstract CategoryDao categoryDao();
    public abstract ActivityEventDao activityEventDao();

    private static volatile AppDatabase INSTANCE;
    private static final int NUMBER_OF_THREADS = 1;
    public static final ExecutorService databaseWriteExecutor =
            Executors.newFixedThreadPool(NUMBER_OF_THREADS);

    public static AppDatabase getDatabase(final Context context) {
        if (INSTANCE == null) {
            synchronized (AppDatabase.class) {
                if (INSTANCE == null) {
                    INSTANCE = Room.databaseBuilder(context.getApplicationContext(),
                                    AppDatabase.class, com.example.sowetomarketplace.data.remote.RemoteConfig.databaseName())
                            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                            .addCallback(sRoomDatabaseCallback)
                            .build();
                }
            }
        }
        return INSTANCE;
    }

    public static synchronized void closeForConnectionChange() {
        if (INSTANCE != null) INSTANCE.close();
        INSTANCE = null;
    }

    public static synchronized void resetForTests() {
        if (INSTANCE != null) INSTANCE.close();
        INSTANCE = null;
    }

    public static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE products ADD COLUMN openingHour INTEGER NOT NULL DEFAULT 8");
            db.execSQL("ALTER TABLE products ADD COLUMN closingHour INTEGER NOT NULL DEFAULT 17");
        }
    };

    public static final Migration MIGRATION_2_3 = new Migration(2, 3) {
        @Override public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE products ADD COLUMN stockQuantity INTEGER NOT NULL DEFAULT 10");
            db.execSQL("ALTER TABLE products ADD COLUMN listingStatus TEXT DEFAULT 'LIVE'");
            db.execSQL("ALTER TABLE products ADD COLUMN pickupEnabled INTEGER NOT NULL DEFAULT 1");
            db.execSQL("ALTER TABLE products ADD COLUMN deliveryEnabled INTEGER NOT NULL DEFAULT 1");
            db.execSQL("ALTER TABLE products ADD COLUMN isDraft INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE products ADD COLUMN sellerLocation TEXT DEFAULT 'Soweto'");
            db.execSQL("ALTER TABLE products ADD COLUMN rating REAL NOT NULL DEFAULT 4.8");
            db.execSQL("CREATE TABLE IF NOT EXISTS favorites (userEmail TEXT NOT NULL, productId TEXT NOT NULL, createdAt INTEGER NOT NULL, PRIMARY KEY(userEmail, productId))");
            db.execSQL("CREATE TABLE IF NOT EXISTS addresses (userEmail TEXT NOT NULL, label TEXT, addressLine TEXT, PRIMARY KEY(userEmail))");
            db.execSQL("CREATE TABLE IF NOT EXISTS demo_orders (orderId TEXT NOT NULL, customerEmail TEXT, deliveryMethod TEXT, sellerNotes TEXT, total REAL NOT NULL, itemCount INTEGER NOT NULL, createdAt INTEGER NOT NULL, PRIMARY KEY(orderId))");
        }
    };

    public static final Migration MIGRATION_3_4 = new Migration(3, 4) {
        @Override public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE products ADD COLUMN sellerAccountId TEXT");
            db.execSQL("ALTER TABLE products ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0");
            db.execSQL("DROP TABLE IF EXISTS favorites");
            db.execSQL("DROP TABLE IF EXISTS addresses");
            db.execSQL("DROP TABLE IF EXISTS demo_orders");
            db.execSQL("CREATE TABLE IF NOT EXISTS accounts (accountId TEXT NOT NULL, normalizedEmail TEXT NOT NULL, displayName TEXT, role TEXT NOT NULL, storeName TEXT, passwordSalt TEXT NOT NULL, passwordHash TEXT NOT NULL, createdAt INTEGER NOT NULL, PRIMARY KEY(accountId))");
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_accounts_normalizedEmail ON accounts(normalizedEmail)");
            db.execSQL("CREATE TABLE IF NOT EXISTS favorites (accountId TEXT NOT NULL, productId TEXT NOT NULL, createdAt INTEGER NOT NULL, PRIMARY KEY(accountId, productId))");
            db.execSQL("CREATE TABLE IF NOT EXISTS addresses (accountId TEXT NOT NULL, label TEXT, addressLine TEXT, PRIMARY KEY(accountId))");
            db.execSQL("CREATE TABLE IF NOT EXISTS persisted_cart (accountId TEXT NOT NULL, productId TEXT NOT NULL, quantity INTEGER NOT NULL, updatedAt INTEGER NOT NULL, PRIMARY KEY(accountId, productId))");
            db.execSQL("CREATE TABLE IF NOT EXISTS demo_orders (orderId TEXT NOT NULL, customerAccountId TEXT NOT NULL, fulfillmentMethod TEXT, deliveryAddress TEXT, sellerNotes TEXT, paymentMethod TEXT, subtotalMinor INTEGER NOT NULL, deliveryFeeMinor INTEGER NOT NULL, totalMinor INTEGER NOT NULL, itemCount INTEGER NOT NULL, createdAt INTEGER NOT NULL, status TEXT NOT NULL, PRIMARY KEY(orderId))");
            db.execSQL("CREATE TABLE IF NOT EXISTS order_items (orderItemId TEXT NOT NULL, orderId TEXT NOT NULL, productId TEXT NOT NULL, vendorAccountId TEXT, titleSnapshot TEXT NOT NULL, unitPriceMinor INTEGER NOT NULL, quantity INTEGER NOT NULL, vendorStatus TEXT NOT NULL, PRIMARY KEY(orderItemId))");
        }
    };

    public static final Migration MIGRATION_4_5 = new Migration(4, 5) {
        @Override public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE accounts ADD COLUMN verified INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE products ADD COLUMN priceUnit TEXT DEFAULT 'piece'");
            db.execSQL("CREATE TABLE IF NOT EXISTS reviews (reviewId TEXT NOT NULL, orderItemId TEXT NOT NULL, productId TEXT NOT NULL, vendorAccountId TEXT, customerAccountId TEXT NOT NULL, reviewerName TEXT, rating INTEGER NOT NULL, comment TEXT, createdAt INTEGER NOT NULL, PRIMARY KEY(reviewId))");
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_reviews_customerAccountId_productId ON reviews(customerAccountId, productId)");
            db.execSQL("CREATE TABLE IF NOT EXISTS categories (categoryId TEXT NOT NULL, name TEXT COLLATE NOCASE NOT NULL, PRIMARY KEY(categoryId))");
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_categories_name ON categories(name)");
            db.execSQL("CREATE TABLE IF NOT EXISTS activity_events (eventId TEXT NOT NULL, actorAccountId TEXT, action TEXT, createdAt INTEGER NOT NULL, PRIMARY KEY(eventId))");
            seedCategories(db);
        }
    };

    public static final Migration MIGRATION_5_6 = new Migration(5, 6) {
        @Override public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("DROP INDEX index_accounts_normalizedEmail");
            db.execSQL("CREATE UNIQUE INDEX index_accounts_normalizedEmail_role ON accounts(normalizedEmail, role)");
        }
    };

    private static void seedCategories(SupportSQLiteDatabase db) {
        String[] names = {"Food", "Fashion", "Home & Decor", "Electronics", "Beauty", "Jewelry", "Other", "Games"};
        for (int i = 0; i < names.length; i++) {
            db.execSQL("INSERT OR IGNORE INTO categories (categoryId, name) VALUES (?, ?)",
                    new Object[]{"category-" + i, names[i]});
        }
    }

    private static final RoomDatabase.Callback sRoomDatabaseCallback = new RoomDatabase.Callback() {
        @Override
        public void onCreate(@NonNull SupportSQLiteDatabase db) {
            super.onCreate(db);
            seedCategories(db);
            if (!com.example.sowetomarketplace.data.remote.RemoteConfig.enabled()) {
                for(ProductEntity product:getInitialProducts()) insertSampleProduct(db, product);
            }
        }
        @Override public void onOpen(@NonNull SupportSQLiteDatabase db) {
            super.onOpen(db);
            if (!com.example.sowetomarketplace.data.remote.RemoteConfig.enabled()) {
                for (Product product : additionalCatalogProducts()) insertSampleProduct(db, ProductEntity.fromDomain(product));
            }
        }
    };

    private static void insertSampleProduct(SupportSQLiteDatabase db, ProductEntity product) {
                    android.content.ContentValues row=new android.content.ContentValues();
                    row.put("id",product.id);row.put("title",product.title);row.put("description",product.description);row.put("category",product.category);
                    row.put("price",product.price);row.put("currency",product.currency);row.put("imageUrl",product.imageUrl);row.put("sellerName",product.sellerName);row.put("sellerAvatarUrl",product.sellerAvatarUrl);
                    row.put("likes",product.likes);row.put("comments",product.comments);row.put("aiTagged",product.aiTagged?1:0);row.put("openingHour",product.openingHour);row.put("closingHour",product.closingHour);
                    row.put("stockQuantity",product.stockQuantity);row.put("listingStatus",product.listingStatus);row.put("pickupEnabled",product.pickupEnabled?1:0);row.put("deliveryEnabled",product.deliveryEnabled?1:0);
                    row.put("isDraft",product.isDraft?1:0);row.put("sellerLocation",product.sellerLocation);row.put("rating",product.rating);row.put("sellerAccountId",product.sellerAccountId);row.put("updatedAt",product.updatedAt);row.put("priceUnit",product.priceUnit);
                    db.insert("products",android.database.sqlite.SQLiteDatabase.CONFLICT_IGNORE,row);
    }

    private static List<ProductEntity> getInitialProducts() {
        List<Product> products = sampleFeed(); products.addAll(sampleTrends()); products.addAll(additionalCatalogProducts());
        List<ProductEntity> entities = new ArrayList<>();
        for (Product product : products) entities.add(ProductEntity.fromDomain(product));
        return entities;
    }

    private static List<Product> additionalCatalogProducts() {
        List<Product> list = new ArrayList<>();
        Product shawarma=new Product("catalog-shawarma","Chicken Shawarma Wrap","Freshly prepared wrap. One item per serving.","Food",65,"ZMW",
            "android.resource://com.example.sowetomarketplace/drawable/catalog_wrap","Market Kitchen",null,0,0,false,0,24);
        shawarma.stockQuantity=12; shawarma.updatedAt=System.currentTimeMillis(); list.add(shawarma);
        Product eggs=new Product("catalog-eggs","Farm Eggs (tray of 30)","One item is one tray containing 30 eggs.","Food",90,"ZMW",
            "android.resource://com.example.sowetomarketplace/drawable/catalog_eggs","Market Groceries",null,0,0,false,0,24);
        eggs.stockQuantity=10; eggs.updatedAt=System.currentTimeMillis(); list.add(eggs);
        Product controller=new Product("catalog-controller","Wireless Game Controller","Wireless controller for compatible games and devices.","Games",450,"ZMW",
            "android.resource://com.example.sowetomarketplace/drawable/catalog_controller","Market Games",null,0,0,false,0,24);
        controller.stockQuantity=8; controller.updatedAt=System.currentTimeMillis(); list.add(controller);
        Product chess=new Product("catalog-chess","Chess Board Set","Board and complete set of chess pieces.","Games",180,"ZMW",
            "android.resource://com.example.sowetomarketplace/drawable/catalog_chess","Market Games",null,0,0,false,0,24);
        chess.stockQuantity=10; chess.updatedAt=System.currentTimeMillis(); list.add(chess);
        Product phone=new Product("catalog-phone","Android Smartphone","Everyday smartphone. Sample configuration for catalog browsing.","Electronics",1800,"ZMW",
            "android.resource://com.example.sowetomarketplace/drawable/catalog_phone","Market Electronics",null,0,0,false,0,24);
        phone.stockQuantity=4; phone.updatedAt=System.currentTimeMillis(); list.add(phone);
        Product headphones=new Product("catalog-headphones","Wireless Headphones","Over-ear headphones for music and games.","Electronics",300,"ZMW",
            "android.resource://com.example.sowetomarketplace/drawable/catalog_headphones","Market Electronics",null,0,0,false,0,24);
        headphones.stockQuantity=18; headphones.updatedAt=System.currentTimeMillis(); list.add(headphones);
        Product laptop=new Product("catalog-laptop","Everyday Laptop","Portable laptop for study and everyday computing.","Electronics",4500,"ZMW",
            "android.resource://com.example.sowetomarketplace/drawable/catalog_laptop","Market Electronics",null,0,0,false,0,24);
        laptop.stockQuantity=3; laptop.updatedAt=System.currentTimeMillis(); list.add(laptop);
        return list;
    }

    private static List<Product> sampleFeed() {
        List<Product> list = new ArrayList<>();
        list.add(new Product("p1", "Handcrafted Zambezi Bowl",
                "Locally carved from Mukwa wood. Food-safe finish.",
                "NEW IN", 240.00, "ZMW",
                "https://images.unsplash.com/photo-1610701596007-11502861dcfa?w=1200",
                "Chikondi Woodworks", null, 128, 14, true, 8, 18));

        list.add(new Product("p2", "Chitenge Tote Bag",
                "Bright chitenge fabric, leather trim, hand-stitched in Lusaka.",
                "CLOTHING", 180.00, "ZMW",
                "https://images.unsplash.com/photo-1591561954557-26941169b49e?w=1200",
                "Mwaba Studio", null, 342, 27, true, 9, 17));

        list.add(new Product("p3", "Roasted Zambian Coffee Beans",
                "Single-origin from Mbala, medium roast, 500g.",
                "SALE", 95.00, "ZMW",
                "https://images.unsplash.com/photo-1447933601403-0c6688de566e?w=1200",
                "Mbala Roasters", null, 76, 5, true, 6, 15));

        list.add(new Product("p4", "Woven Grass Basket",
                "Traditional Tonga basket, natural dyes, one-of-a-kind.",
                "HOME", 310.00, "ZMW",
                "https://images.unsplash.com/photo-1595079676339-1534801ad6cf?w=1200",
                "Southern Weavers", null, 210, 19, false, 8, 16));

        list.add(new Product("p5", "Handmade Beaded Necklace",
                "Authentic Zambian beadwork, vibrant royal colors.",
                "JEWELRY", 150.00, "ZMW",
                "https://images.unsplash.com/photo-1515562141207-7a88fb7ce338?w=1200",
                "Soweto Bead Masters", null, 412, 38, true, 8, 19));

        list.add(new Product("p6", "Ankara Print Jacket",
                "Bold statement jacket crafted by Soweto fashion designers.",
                "CLOTHING", 650.00, "ZMW",
                "https://images.unsplash.com/photo-1558769132-cb1aea458c5e?w=1200",
                "Orlando Fashion Hub", null, 520, 45, true, 9, 20));

        return list;
    }

    private static List<Product> sampleTrends() {
        List<Product> list = new ArrayList<>();
        list.add(new Product("t1", "Gold-Plated Copper Bangles",
                "Hand-forged by local metal artisans in Soweto.",
                "JEWELRY", 290.00, "ZMW",
                "https://images.unsplash.com/photo-1535632066927-ab7c9ab60908?w=1200",
                "Soweto Metalsmiths", null, 890, 62, true, 9, 18));

        list.add(new Product("t2", "Organic Moringa Face Serum",
                "Pure botanical glow serum harvested locally.",
                "NEW IN", 195.00, "ZMW",
                "https://images.unsplash.com/photo-1608248597359-994b630327f3?w=1200",
                "Zambezi Botanicals", null, 645, 51, true, 8, 17));

        list.add(new Product("t3", "Chitenge Wrap Dress",
                "Comfortable breathable cotton wrap dress on special seasonal discount.",
                "SALE", 320.00, "ZMW",
                "https://images.unsplash.com/photo-1572804013309-59a88b7e92f1?w=1200",
                "Vili Creations", null, 1200, 94, true, 9, 19));

        return list;
    }

}
