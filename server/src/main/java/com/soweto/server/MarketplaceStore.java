package com.soweto.server;

import com.google.gson.*;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.util.*;

/** One synchronized JDBC connection serializes transactions across HTTP workers. */
final class MarketplaceStore implements AutoCloseable {
    private static final String ACCOUNT_SCHEMA = "(accountId TEXT PRIMARY KEY,normalizedEmail TEXT NOT NULL,"
            + "displayName TEXT NOT NULL,role TEXT NOT NULL CHECK(role IN ('CUSTOMER','SELLER','ADMIN')),"
            + "storeName TEXT,verified INTEGER NOT NULL DEFAULT 0,passwordSalt TEXT NOT NULL,"
            + "passwordHash TEXT NOT NULL,createdAt INTEGER NOT NULL,UNIQUE(normalizedEmail,role))";
    private static final String PUBLIC_ACCOUNT = "accountId,normalizedEmail,displayName,role,storeName,verified,createdAt";
    private static final String PRODUCT = "id,title,description,category,priceMinor/100.0 AS price,currency,imageUrl,sellerName,sellerAvatarUrl,likes,comments,aiTagged,openingHour,closingHour,stockQuantity,listingStatus,pickupEnabled,deliveryEnabled,isDraft,sellerLocation,rating,sellerAccountId,updatedAt,priceUnit";
    private static final String VISIBLE = "isDraft=0 AND listingStatus IN ('LIVE','LOW_STOCK') AND stockQuantity>0";
    private static final Set<String> BOOLEAN_COLUMNS = Set.of("verified", "aiTagged", "pickupEnabled", "deliveryEnabled", "isDraft");
    private final Connection db;

    MarketplaceStore(Path path, Map<String, String> environment) throws SQLException, IOException {
        Path absolute = path.toAbsolutePath();
        if (absolute.getParent() != null) Files.createDirectories(absolute.getParent());
        db = DriverManager.getConnection("jdbc:sqlite:" + absolute);
        try {
            execute("PRAGMA foreign_keys=ON"); execute("PRAGMA busy_timeout=5000"); execute("PRAGMA journal_mode=WAL");
            schema(); bootstrap(environment);
        } catch (SQLException | RuntimeException failure) { db.close(); throw failure; }
    }

    private void schema() throws SQLException {
        execute("CREATE TABLE IF NOT EXISTS accounts" + ACCOUNT_SCHEMA);
        execute("CREATE TABLE IF NOT EXISTS sessions(tokenHash TEXT PRIMARY KEY,accountId TEXT NOT NULL REFERENCES accounts(accountId),expiresAt INTEGER NOT NULL)");
        execute("CREATE TABLE IF NOT EXISTS categories(categoryId TEXT PRIMARY KEY,name TEXT NOT NULL COLLATE NOCASE UNIQUE)");
        execute("CREATE TABLE IF NOT EXISTS products(id TEXT PRIMARY KEY,title TEXT NOT NULL,description TEXT NOT NULL,category TEXT NOT NULL,priceMinor INTEGER NOT NULL CHECK(priceMinor>0),currency TEXT NOT NULL,imageUrl TEXT,sellerName TEXT NOT NULL,sellerAvatarUrl TEXT,likes INTEGER NOT NULL DEFAULT 0,comments INTEGER NOT NULL DEFAULT 0,aiTagged INTEGER NOT NULL DEFAULT 0,openingHour INTEGER NOT NULL,closingHour INTEGER NOT NULL,stockQuantity INTEGER NOT NULL CHECK(stockQuantity>=0),listingStatus TEXT NOT NULL,pickupEnabled INTEGER NOT NULL,deliveryEnabled INTEGER NOT NULL,isDraft INTEGER NOT NULL,sellerLocation TEXT NOT NULL,rating REAL NOT NULL DEFAULT 0,sellerAccountId TEXT NOT NULL REFERENCES accounts(accountId),updatedAt INTEGER NOT NULL,priceUnit TEXT NOT NULL DEFAULT 'piece',deleted INTEGER NOT NULL DEFAULT 0)");
        execute("CREATE INDEX IF NOT EXISTS products_owner ON products(sellerAccountId)");
        execute("CREATE TABLE IF NOT EXISTS orders(orderId TEXT PRIMARY KEY,customerAccountId TEXT NOT NULL REFERENCES accounts(accountId),fulfillmentMethod TEXT NOT NULL,deliveryAddress TEXT,sellerNotes TEXT,paymentMethod TEXT NOT NULL,subtotalMinor INTEGER NOT NULL,deliveryFeeMinor INTEGER NOT NULL,totalMinor INTEGER NOT NULL,itemCount INTEGER NOT NULL,createdAt INTEGER NOT NULL,status TEXT NOT NULL)");
        execute("CREATE INDEX IF NOT EXISTS orders_customer ON orders(customerAccountId,createdAt)");
        execute("CREATE TABLE IF NOT EXISTS order_items(orderItemId TEXT PRIMARY KEY,orderId TEXT NOT NULL REFERENCES orders(orderId),productId TEXT NOT NULL REFERENCES products(id),vendorAccountId TEXT NOT NULL REFERENCES accounts(accountId),titleSnapshot TEXT NOT NULL,unitPriceMinor INTEGER NOT NULL,quantity INTEGER NOT NULL CHECK(quantity>0),vendorStatus TEXT NOT NULL)");
        execute("CREATE INDEX IF NOT EXISTS order_items_vendor ON order_items(vendorAccountId,orderId)");
        execute("CREATE TABLE IF NOT EXISTS order_requests(customerAccountId TEXT NOT NULL REFERENCES accounts(accountId),requestId TEXT NOT NULL,fingerprint TEXT NOT NULL,orderId TEXT NOT NULL REFERENCES orders(orderId),PRIMARY KEY(customerAccountId,requestId))");
        execute("CREATE TABLE IF NOT EXISTS reviews(reviewId TEXT PRIMARY KEY,orderItemId TEXT NOT NULL REFERENCES order_items(orderItemId),productId TEXT NOT NULL REFERENCES products(id),vendorAccountId TEXT NOT NULL REFERENCES accounts(accountId),customerAccountId TEXT NOT NULL REFERENCES accounts(accountId),reviewerName TEXT NOT NULL,rating REAL NOT NULL CHECK(rating>=1 AND rating<=5),comment TEXT NOT NULL,createdAt INTEGER NOT NULL,UNIQUE(customerAccountId,productId))");
        execute("CREATE TABLE IF NOT EXISTS activity_events(eventId TEXT PRIMARY KEY,actorAccountId TEXT REFERENCES accounts(accountId),action TEXT NOT NULL,createdAt INTEGER NOT NULL)");
        execute("CREATE TABLE IF NOT EXISTS images(imageId TEXT PRIMARY KEY,ownerAccountId TEXT NOT NULL REFERENCES accounts(accountId),mimeType TEXT NOT NULL,content BLOB NOT NULL,createdAt INTEGER NOT NULL)");
        migrateAccounts();
    }

    private void migrateAccounts() throws SQLException {
        // SQLite cannot drop a table-level UNIQUE constraint in place.
        if (one("PRAGMA user_version").get("user_version").getAsInt() >= 2) return;
        execute("PRAGMA foreign_keys=OFF");
        try {
            transaction(() -> {
                int version = one("PRAGMA user_version").get("user_version").getAsInt();
                if (version >= 2) return null;
                execute("CREATE TABLE accounts_v2" + ACCOUNT_SCHEMA);
                execute("INSERT INTO accounts_v2 SELECT * FROM accounts");
                execute("DROP TABLE accounts");
                execute("ALTER TABLE accounts_v2 RENAME TO accounts");
                if (one("PRAGMA foreign_key_check") != null) {
                    throw new SQLException("Account migration would leave invalid references");
                }
                // Seed only on a new database so category deletions survive upgrades.
                if (version == 0) {
                    for (String category : List.of("Food", "Clothing", "Home", "Jewelry", "Beauty", "Agriculture", "Other"))
                        execute("INSERT OR IGNORE INTO categories VALUES(?,?)", uuid(), category);
                }
                execute("PRAGMA user_version=2");
                return null;
            });
        } finally {
            execute("PRAGMA foreign_keys=ON");
        }
    }

    private void bootstrap(Map<String,String> environment) throws SQLException {
        String email = environment.getOrDefault("MARKET_ADMIN_EMAIL", "").trim();
        String password = environment.getOrDefault("MARKET_ADMIN_PASSWORD", "");
        if (email.isEmpty() && password.isEmpty()) return;
        if (email.isEmpty() || password.isEmpty()) throw new IllegalArgumentException("Configure both MARKET_ADMIN_EMAIL and MARKET_ADMIN_PASSWORD");
        validateCredentials(email, password);
        String normalizedEmail = normalize(email);
        transaction(() -> {
            JsonObject existing = one("SELECT role FROM accounts WHERE normalizedEmail=?", normalizedEmail);
            if (existing == null) insertAccount("ADMIN", normalizedEmail, password, "Marketplace administrator", null);
            else if (!"ADMIN".equals(str(existing, "role", ""))) {
                throw new IllegalArgumentException("Configured admin email belongs to a non-admin account");
            }
            return null;
        });
    }

    synchronized JsonObject register(JsonObject input) throws SQLException {
        String role = str(input,"role","");
        if ("ADMIN".equals(role)) throw new ApiException(403,"Administrator registration is disabled");
        if (!Set.of("CUSTOMER","SELLER").contains(role)) throw new ApiException(400,"Choose CUSTOMER or SELLER");
        String email = normalize(str(input,"email","")); String password = str(input,"password","");
        validateCredentials(email,password);
        String name = required(input,"displayName",120); String store = "SELLER".equals(role) ? required(input,"storeName",120) : null;
        return transaction(() -> {
            if (one("SELECT accountId FROM accounts WHERE normalizedEmail=? AND (role=? OR role='ADMIN')", email, role) != null) {
                throw new ApiException(409, "This email is already in use for this role or reserved for administration");
            }
            JsonObject account = insertAccount(role, email, password, name, store);
            event(str(account, "accountId", ""), "ACCOUNT_REGISTERED");
            return session(account);
        });
    }

    private JsonObject insertAccount(String role,String email,String password,String name,String store) throws SQLException {
        String id=uuid(), salt=PasswordService.salt();
        execute("INSERT INTO accounts VALUES(?,?,?,?,?,?,?,?,?)",id,email,name,role,store,false,salt,PasswordService.hash(password,salt),now());
        return account(id);
    }

    synchronized JsonObject login(JsonObject input) throws SQLException {
        String password = str(input,"password","");
        if(password.length()>1024) throw new ApiException(400,"Password is too long");
        String email = normalize(str(input, "email", ""));
        String role = str(input, "role", "");
        JsonObject row = one("SELECT * FROM accounts WHERE normalizedEmail=? AND role=?", email, role);
        if (row == null) {
            JsonObject other = one("SELECT * FROM accounts WHERE normalizedEmail=? LIMIT 1", email);
            if (other != null && PasswordService.verify(password, str(other, "passwordSalt", ""), str(other, "passwordHash", ""))) {
                throw new ApiException(403, "This account uses a different role");
            }
        }
        if (row == null || !PasswordService.verify(password, str(row, "passwordSalt", ""), str(row, "passwordHash", ""))) {
            throw new ApiException(401, "Email or password is incorrect");
        }
        return session(account(str(row,"accountId","")));
    }

    private JsonObject session(JsonObject account) throws SQLException {
        String token=PasswordService.randomToken();
        execute("DELETE FROM sessions WHERE expiresAt<?",now());
        execute("INSERT INTO sessions VALUES(?,?,?)",PasswordService.digest(token),str(account,"accountId",""),now()+7L*24*60*60*1000);
        JsonObject result=new JsonObject(); result.addProperty("token",token); result.add("account",account); return result;
    }

    synchronized JsonObject authenticate(String token) throws SQLException {
        if(token==null || token.isEmpty() || token.length()>200) throw new ApiException(401,"Sign in to continue");
        JsonObject row=one("SELECT accountId FROM sessions WHERE tokenHash=? AND expiresAt>?",PasswordService.digest(token),now());
        if(row==null) throw new ApiException(401,"Your session has expired. Sign in again");
        return account(str(row,"accountId",""));
    }

    synchronized void logout(String token) throws SQLException { execute("DELETE FROM sessions WHERE tokenHash=?",PasswordService.digest(token)); }
    private JsonObject account(String id) throws SQLException { return one("SELECT "+PUBLIC_ACCOUNT+" FROM accounts WHERE accountId=?",id); }

    synchronized JsonObject catalog() throws SQLException {
        JsonObject result=new JsonObject();
        result.add("products",rows("SELECT "+PRODUCT+" FROM products WHERE deleted=0 AND "+VISIBLE+" ORDER BY updatedAt DESC,id"));
        result.add("categories",rows("SELECT * FROM categories ORDER BY name"));
        return result;
    }

    synchronized JsonArray mine(JsonObject actor) throws SQLException {
        role(actor,"SELLER");
        return rows("SELECT "+PRODUCT+" FROM products WHERE deleted=0 AND sellerAccountId=? ORDER BY updatedAt DESC,id",str(actor,"accountId",""));
    }

    synchronized JsonObject product(String id,JsonObject actor) throws SQLException {
        JsonObject value=one("SELECT "+PRODUCT+" FROM products WHERE id=? AND deleted=0",id);
        if(value==null) throw new ApiException(404,"Product not found");
        boolean owned=actor!=null && str(actor,"accountId","").equals(str(value,"sellerAccountId",""));
        boolean visible=!bool(value,"isDraft",false) && Set.of("LIVE","LOW_STOCK").contains(str(value,"listingStatus","")) && integer(value,"stockQuantity",0,0,1_000_000)>0;
        if(!visible && !owned) throw new ApiException(404,"Product not found");
        return value;
    }

    synchronized JsonObject saveProduct(JsonObject actor,String id,JsonObject input,boolean creating) throws SQLException {
        role(actor,"SELLER");
        String owner=str(actor,"accountId","");
        long priorVersion=0, revision=now();
        if(creating) {
            id=str(input,"id","").trim(); if(id.isEmpty()) id=uuid();
            if(!id.matches("[A-Za-z0-9_-]{1,120}")) throw new ApiException(400,"Invalid product id");
            if(one("SELECT id FROM products WHERE id=?",id)!=null) throw new ApiException(409,"Product id already exists");
        } else {
            JsonObject current=ownedProduct(id,owner);
            priorVersion=current.get("updatedAt").getAsLong();
            if(input.has("expectedUpdatedAt")) {
                long expected;
                try {expected=decimal(input,"expectedUpdatedAt",null).longValueExact();}
                catch(ArithmeticException invalid) {throw new ApiException(400,"expectedUpdatedAt must be a whole timestamp");}
                if(expected!=priorVersion) throw new ApiException(409,"This listing changed. Refresh it before saving to protect current stock");
            }
            revision=Math.max(revision,priorVersion+1);
        }
        String title=required(input,"title",120), description=bounded(input,"description",4000), category=required(input,"category",120);
        long price=price(input); int stock=integer(input,"stockQuantity",10,0,1_000_000);
        boolean draft=bool(input,"isDraft",false), pickup=bool(input,"pickupEnabled",true), delivery=bool(input,"deliveryEnabled",true);
        String status=str(input,"listingStatus",draft?"DRAFT":"LIVE");
        if(!Set.of("LIVE","LOW_STOCK","PAUSED","DRAFT").contains(status)) throw new ApiException(400,"Invalid listing status");
        if("DRAFT".equals(status)) draft=true;
        if(!draft && stock==0) status="PAUSED";
        if(!draft && !pickup && !delivery) throw new ApiException(400,"Choose pickup or delivery");
        String unit=str(input,"priceUnit","piece");
        if(!Set.of("piece","kg","bag","litre").contains(unit)) throw new ApiException(400,"Choose piece, kg, bag or litre");
        String currency=str(input,"currency","ZMW"); if(!"ZMW".equals(currency)) throw new ApiException(400,"Only ZMW prices are supported");
        int opening=integer(input,"openingHour",8,0,23), closing=integer(input,"closingHour",17,0,24);
        if(opening>=closing) throw new ApiException(400,"Closing hour must be after opening hour");
        String image=bounded(input,"imageUrl",2048);
        if(!image.isEmpty() && !image.startsWith("/api/v1/images/") && !image.startsWith("https://")) throw new ApiException(400,"Upload a shared image or use an HTTPS image URL");
        if(creating) {
            execute("INSERT INTO products(id,title,description,category,priceMinor,currency,imageUrl,sellerName,sellerAvatarUrl,openingHour,closingHour,stockQuantity,listingStatus,pickupEnabled,deliveryEnabled,isDraft,sellerLocation,sellerAccountId,updatedAt,priceUnit) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                id,title,description,category,price,currency,image,str(actor,"storeName",str(actor,"displayName","Vendor")),null,opening,closing,stock,status,pickup,delivery,draft,bounded(input,"sellerLocation",240),owner,revision,unit);
        } else {
            int changed=execute("UPDATE products SET title=?,description=?,category=?,priceMinor=?,currency=?,imageUrl=?,openingHour=?,closingHour=?,stockQuantity=?,listingStatus=?,pickupEnabled=?,deliveryEnabled=?,isDraft=?,sellerLocation=?,updatedAt=?,priceUnit=? WHERE id=? AND sellerAccountId=? AND deleted=0 AND updatedAt=?",
                title,description,category,price,currency,image,opening,closing,stock,status,pickup,delivery,draft,bounded(input,"sellerLocation",240),revision,unit,id,owner,priorVersion);
            if(changed!=1) throw new ApiException(409,"This listing changed. Refresh it before saving");
        }
        event(owner,creating?"LISTING_CREATED":"LISTING_UPDATED");
        return product(id,actor);
    }

    private JsonObject ownedProduct(String id,String owner) throws SQLException {
        JsonObject existing=one("SELECT sellerAccountId,updatedAt FROM products WHERE id=? AND deleted=0",id);
        if(existing==null) throw new ApiException(404,"Product not found");
        if(!owner.equals(str(existing,"sellerAccountId",""))) throw new ApiException(403,"This listing belongs to another vendor");
        return existing;
    }

    synchronized void deleteProduct(JsonObject actor,String id) throws SQLException {
        role(actor,"SELLER"); String owner=str(actor,"accountId",""); ownedProduct(id,owner);
        // Retain referenced products for historical orders and reviews.
        execute("UPDATE products SET deleted=1,updatedAt=? WHERE id=? AND sellerAccountId=?",now(),id,owner);
        event(owner,"LISTING_DELETED");
    }

    synchronized JsonObject placeOrder(JsonObject actor,JsonObject input,String headerKey) throws SQLException {
        role(actor,"CUSTOMER");
        String buyer=str(actor,"accountId","");
        String method=str(input,"fulfillmentMethod","");
        if(!Set.of("PICKUP","DELIVERY").contains(method)) throw new ApiException(400,"Choose PICKUP or DELIVERY");
        String address=bounded(input,"deliveryAddress",1000), notes=bounded(input,"sellerNotes",2000);
        if("DELIVERY".equals(method) && address.isEmpty()) throw new ApiException(400,"Enter a delivery address");
        String payment=str(input,"paymentMethod","CASH_SIMULATED");
        if(!Set.of("CASH_SIMULATED","MOBILE_MONEY_SIMULATED").contains(payment)) throw new ApiException(400,"Choose a simulated payment method");
        if(!input.has("items") || !input.get("items").isJsonArray()) throw new ApiException(400,"Order items are required");
        JsonArray submitted=input.getAsJsonArray("items");
        if(submitted.isEmpty() || submitted.size()>100) throw new ApiException(400,"Choose between 1 and 100 items");
        TreeMap<String,Integer> quantities=new TreeMap<>();
        for(JsonElement item:submitted) {
            if(!item.isJsonObject()) throw new ApiException(400,"Invalid order item");
            JsonObject value=item.getAsJsonObject(); String id=required(value,"productId",120);
            int quantity=integer(value,"quantity",0,1,10_000);
            long merged=(long)quantities.getOrDefault(id,0)+quantity;
            if(merged>10_000) throw new ApiException(400,"Too many units of a product");
            quantities.put(id,(int)merged);
        }
        String requestId=bounded(input,"requestId",120);
        if(headerKey!=null && !headerKey.isBlank()) {
            if(headerKey.length()>120 || !requestId.isEmpty() && !requestId.equals(headerKey)) throw new ApiException(400,"Conflicting request id");
            requestId=headerKey;
        }
        JsonObject fingerprintData=new JsonObject();
        fingerprintData.add("items",new Gson().toJsonTree(quantities)); fingerprintData.addProperty("fulfillmentMethod",method);
        fingerprintData.addProperty("deliveryAddress",address);fingerprintData.addProperty("sellerNotes",notes);fingerprintData.addProperty("paymentMethod",payment);
        String fingerprint=PasswordService.digest(fingerprintData.toString()), finalRequestId=requestId;
        return transaction(() -> {
            if(!finalRequestId.isEmpty()) {
                JsonObject prior=one("SELECT * FROM order_requests WHERE customerAccountId=? AND requestId=?",buyer,finalRequestId);
                if(prior!=null) {
                    if(!fingerprint.equals(str(prior,"fingerprint",""))) throw new ApiException(409,"This request id was used for a different order");
                    return orderResponse(str(prior,"orderId",""));
                }
            }
            String orderId=uuid(); long subtotal=0; int count=0;
            List<JsonObject> products=new ArrayList<>();
            for(Map.Entry<String,Integer> entry:quantities.entrySet()) {
                JsonObject product=one("SELECT * FROM products WHERE id=? AND deleted=0",entry.getKey());
                if(product==null || bool(product,"isDraft",false) || !Set.of("LIVE","LOW_STOCK").contains(str(product,"listingStatus",""))) throw new ApiException(409,"An item is no longer available");
                int stock=product.get("stockQuantity").getAsInt(), quantity=entry.getValue();
                if(stock<quantity) throw new ApiException(409,str(product,"title","Item")+" does not have enough stock");
                if("PICKUP".equals(method) && !bool(product,"pickupEnabled",false) || "DELIVERY".equals(method) && !bool(product,"deliveryEnabled",false)) throw new ApiException(400,"Not every item supports this fulfilment method");
                subtotal=Math.addExact(subtotal,Math.multiplyExact(product.get("priceMinor").getAsLong(),quantity)); count+=quantity;
                products.add(product);
            }
            long deliveryFee="DELIVERY".equals(method)?2500:0;
            execute("INSERT INTO orders VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",orderId,buyer,method,address,notes,payment,subtotal,deliveryFee,subtotal+deliveryFee,count,now(),"PLACED");
            for(JsonObject product:products) {
                String id=str(product,"id",""); int quantity=quantities.get(id), remaining=product.get("stockQuantity").getAsInt()-quantity;
                String status=remaining==0?"PAUSED":remaining<=2?"LOW_STOCK":"LIVE";
                if(execute("UPDATE products SET stockQuantity=stockQuantity-?,listingStatus=?,updatedAt=MAX(updatedAt+1,?) WHERE id=? AND stockQuantity>=? AND deleted=0",quantity,status,now(),id,quantity)!=1) throw new ApiException(409,"Stock changed. Please try again");
                execute("INSERT INTO order_items VALUES(?,?,?,?,?,?,?,?)",uuid(),orderId,id,str(product,"sellerAccountId",""),str(product,"title",""),product.get("priceMinor").getAsLong(),quantity,"PLACED");
            }
            if(!finalRequestId.isEmpty()) execute("INSERT INTO order_requests VALUES(?,?,?,?)",buyer,finalRequestId,fingerprint,orderId);
            event(buyer,"ORDER_PLACED");
            return orderResponse(orderId);
        });
    }

    private JsonObject orderResponse(String orderId) throws SQLException {
        JsonObject result=new JsonObject(); result.add("order",one("SELECT * FROM orders WHERE orderId=?",orderId));
        result.add("items",rows("SELECT * FROM order_items WHERE orderId=? ORDER BY orderItemId",orderId)); return result;
    }

    synchronized JsonObject orders(JsonObject actor) throws SQLException {
        String id=str(actor,"accountId",""); JsonObject result=new JsonObject();
        if("CUSTOMER".equals(str(actor,"role",""))) {
            result.add("orders",rows("SELECT * FROM orders WHERE customerAccountId=? ORDER BY createdAt DESC,orderId",id));
            result.add("items",rows("SELECT i.* FROM order_items i JOIN orders o ON o.orderId=i.orderId WHERE o.customerAccountId=? ORDER BY o.createdAt DESC,i.orderItemId",id));
        } else {
            role(actor,"SELLER");
            result.add("orders",rows("SELECT * FROM orders WHERE orderId IN (SELECT orderId FROM order_items WHERE vendorAccountId=?) ORDER BY createdAt DESC,orderId",id));
            result.add("items",rows("SELECT * FROM order_items WHERE vendorAccountId=? ORDER BY orderId,orderItemId",id));
        }
        return result;
    }

    synchronized JsonObject updateStatus(JsonObject actor,String id,JsonObject input) throws SQLException {
        role(actor,"SELLER"); String vendor=str(actor,"accountId",""); String desired=required(input,"status",20);
        return transaction(() -> {
            JsonObject item=one("SELECT * FROM order_items WHERE orderItemId=?",id);
            if(item==null) throw new ApiException(404,"Order item not found");
            if(!vendor.equals(str(item,"vendorAccountId",""))) throw new ApiException(403,"This order item belongs to another vendor");
            List<String> progression=List.of("PLACED","ACCEPTED","READY","COMPLETED");
            String current=str(item,"vendorStatus","");
            int position=progression.indexOf(current);
            if(!desired.equals(current) && (position>=3 || position<0 || !progression.get(position+1).equals(desired))) throw new ApiException(409,"Follow PLACED, ACCEPTED, READY, COMPLETED in order");
            execute("UPDATE order_items SET vendorStatus=? WHERE orderItemId=? AND vendorAccountId=?",desired,id,vendor);
            String orderId=str(item,"orderId","");
            JsonObject earliest=one("SELECT vendorStatus FROM order_items WHERE orderId=? ORDER BY CASE vendorStatus WHEN 'PLACED' THEN 0 WHEN 'ACCEPTED' THEN 1 WHEN 'READY' THEN 2 ELSE 3 END LIMIT 1",orderId);
            execute("UPDATE orders SET status=? WHERE orderId=?",str(earliest,"vendorStatus","PLACED"),orderId);
            event(vendor,"ORDER_ITEM_"+desired);
            return one("SELECT * FROM order_items WHERE orderItemId=?",id);
        });
    }

    synchronized JsonArray reviews(String productId) throws SQLException {
        return rows("SELECT * FROM reviews WHERE productId=? ORDER BY createdAt DESC,reviewId",productId);
    }

    synchronized JsonObject review(JsonObject actor,JsonObject input) throws SQLException {
        role(actor,"CUSTOMER"); String buyer=str(actor,"accountId","");
        String itemId=required(input,"orderItemId",120), comment=required(input,"comment",2000);
        double rating=decimal(input,"rating",null).doubleValue();
        if(!Double.isFinite(rating) || rating<1 || rating>5) throw new ApiException(400,"Rating must be between 1 and 5");
        return transaction(() -> {
            JsonObject item=one("SELECT i.*,o.customerAccountId FROM order_items i JOIN orders o ON o.orderId=i.orderId WHERE orderItemId=?",itemId);
            if(item==null) throw new ApiException(404,"Order item not found");
            if(!buyer.equals(str(item,"customerAccountId",""))) throw new ApiException(403,"Only the purchasing customer can review this item");
            if(!"COMPLETED".equals(str(item,"vendorStatus",""))) throw new ApiException(409,"Complete the purchase before reviewing");
            String productId=str(item,"productId","");
            if(one("SELECT reviewId FROM reviews WHERE customerAccountId=? AND productId=?",buyer,productId)!=null) throw new ApiException(409,"You already reviewed this product");
            String id=uuid();
            execute("INSERT INTO reviews VALUES(?,?,?,?,?,?,?,?,?)",id,itemId,productId,str(item,"vendorAccountId",""),buyer,str(actor,"displayName","Customer"),rating,comment,now());
            // Product ratings reflect actual customer reviews only.
            execute("UPDATE products SET rating=(SELECT AVG(rating) FROM reviews WHERE productId=?) WHERE id=?",productId,productId);
            event(buyer,"REVIEW_CREATED"); return one("SELECT * FROM reviews WHERE reviewId=?",id);
        });
    }

    synchronized JsonObject overview(JsonObject actor) throws SQLException {
        role(actor,"ADMIN"); JsonObject result=new JsonObject();
        result.add("accounts",rows("SELECT "+PUBLIC_ACCOUNT+" FROM accounts ORDER BY createdAt DESC"));
        result.add("categories",rows("SELECT * FROM categories ORDER BY name"));
        result.add("events",rows("SELECT * FROM activity_events ORDER BY createdAt DESC,eventId LIMIT 100"));
        result.add("products",rows("SELECT "+PRODUCT+" FROM products WHERE deleted=0 ORDER BY updatedAt DESC"));
        return result;
    }

    synchronized JsonObject verifySeller(JsonObject actor,String id,JsonObject input) throws SQLException {
        role(actor,"ADMIN");
        if(!input.has("verified") || input.get("verified").isJsonNull()) throw new ApiException(400,"verified must be true or false");
        boolean verified=bool(input,"verified",false);
        if(execute("UPDATE accounts SET verified=? WHERE accountId=? AND role='SELLER'",verified,id)!=1) throw new ApiException(404,"Vendor not found");
        event(str(actor,"accountId",""),verified?"VENDOR_VERIFIED":"VENDOR_UNVERIFIED"); return account(id);
    }

    synchronized JsonObject category(JsonObject actor,JsonObject input) throws SQLException {
        role(actor,"ADMIN"); String name=required(input,"name",80);
        if(one("SELECT categoryId FROM categories WHERE name=? COLLATE NOCASE",name)!=null) throw new ApiException(409,"Category already exists");
        String id=uuid(); execute("INSERT INTO categories VALUES(?,?)",id,name);
        event(str(actor,"accountId",""),"CATEGORY_CREATED"); return one("SELECT * FROM categories WHERE categoryId=?",id);
    }

    synchronized void deleteCategory(JsonObject actor,String id) throws SQLException {
        role(actor,"ADMIN");
        if(execute("DELETE FROM categories WHERE categoryId=?",id)!=1) throw new ApiException(404,"Category not found");
        event(str(actor,"accountId",""),"CATEGORY_DELETED");
    }

    synchronized JsonObject vendor(String id) throws SQLException {
        JsonObject account=one("SELECT accountId,displayName,storeName,verified FROM accounts WHERE accountId=? AND role='SELLER'",id);
        if(account==null) throw new ApiException(404,"Vendor not found"); return account;
    }

    synchronized JsonObject upload(JsonObject actor,JsonObject input) throws SQLException {
        role(actor,"SELLER"); String mime=required(input,"mimeType",50);
        if(!Set.of("image/png","image/jpeg","image/webp").contains(mime)) throw new ApiException(400,"Upload PNG, JPEG or WebP images");
        String encoded=str(input,"base64","");
        if(encoded.length()>2_796_204) throw new ApiException(413,"Image must be at most 2 MiB");
        byte[] bytes;
        try { bytes=Base64.getDecoder().decode(encoded); } catch(IllegalArgumentException failure) {throw new ApiException(400,"Invalid base64 image");}
        if(bytes.length>2*1024*1024) throw new ApiException(413,"Image must be at most 2 MiB");
        if(!imageMagic(bytes,mime)) throw new ApiException(400,"Image bytes do not match the MIME type");
        String id=uuid(); execute("INSERT INTO images VALUES(?,?,?,?,?)",id,str(actor,"accountId",""),mime,bytes,now());
        JsonObject result=new JsonObject(); result.addProperty("imageUrl","/api/v1/images/"+id); return result;
    }

    record Image(String mimeType,byte[] bytes) {}
    synchronized Image image(String id) throws SQLException {
        try(PreparedStatement statement=db.prepareStatement("SELECT mimeType,content FROM images WHERE imageId=?")) {
            statement.setString(1,id); try(ResultSet result=statement.executeQuery()) {
                if(!result.next()) throw new ApiException(404,"Image not found");
                return new Image(result.getString(1),result.getBytes(2));
            }
        }
    }

    private static boolean imageMagic(byte[] value,String mime) {
        if("image/png".equals(mime)) return value.length>=8 && Arrays.equals(Arrays.copyOf(value,8),new byte[]{(byte)137,80,78,71,13,10,26,10});
        if("image/jpeg".equals(mime)) return value.length>=3 && value[0]==(byte)255 && value[1]==(byte)216 && value[2]==(byte)255;
        return value.length>=12 && value[0]=='R' && value[1]=='I' && value[2]=='F' && value[3]=='F' && value[8]=='W' && value[9]=='E' && value[10]=='B' && value[11]=='P';
    }

    @FunctionalInterface private interface SqlWork<T> {T run() throws SQLException;}
    private <T> T transaction(SqlWork<T> work) throws SQLException {
        execute("BEGIN IMMEDIATE");
        try {T result=work.run();execute("COMMIT");return result;}
        catch(SQLException | RuntimeException failure) {
            try {execute("ROLLBACK");} catch(SQLException rollback) {failure.addSuppressed(rollback);}
            throw failure;
        }
    }

    private static String bounded(JsonObject input,String key,int max) {
        String value=str(input,key,"").trim(); if(value.length()>max) throw new ApiException(400,key+" is too long"); return value;
    }
    private static boolean bool(JsonObject input,String key,boolean fallback) {
        if(!input.has(key) || input.get(key).isJsonNull()) return fallback;
        JsonElement value=input.get(key);
        if(!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean()) throw new ApiException(400,key+" must be true or false");
        return value.getAsBoolean();
    }
    private static BigDecimal decimal(JsonObject input,String key,BigDecimal fallback) {
        if(!input.has(key) || input.get(key).isJsonNull()) {
            if(fallback!=null) return fallback; throw new ApiException(400,key+" is required");
        }
        JsonElement value=input.get(key);
        if(!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) throw new ApiException(400,key+" must be a number");
        // Bound the literal before conversion, then its scale before rounding. A tiny
        // value such as 1e-100000000 otherwise expands a huge power of ten in setScale.
        if(value.getAsString().length()>64) throw new ApiException(400,key+" has too many digits");
        try {
            BigDecimal number=value.getAsBigDecimal();
            if(number.precision()>32 || number.scale()<-20 || number.scale()>20) throw new ApiException(400,key+" has excessive precision or exponent");
            return number;
        } catch(NumberFormatException invalid) {throw new ApiException(400,key+" must be finite");}
    }
    private static int integer(JsonObject input,String key,int fallback,int minimum,int maximum) {
        try {int value=decimal(input,key,BigDecimal.valueOf(fallback)).intValueExact();
            if(value<minimum || value>maximum) throw new ApiException(400,key+" is out of range"); return value;
        } catch(ArithmeticException invalid) {throw new ApiException(400,key+" must be a whole number");}
    }
    private static long price(JsonObject input) {
        BigDecimal value=decimal(input,"price",null);
        if(value.signum()<=0 || value.compareTo(BigDecimal.valueOf(10_000_000))>0) throw new ApiException(400,"Price must be positive and at most ZMW 10000000");
        try {long minor=value.movePointRight(2).setScale(0,RoundingMode.HALF_UP).longValueExact();
            if(minor<=0) throw new ApiException(400,"Price must be at least ZMW 0.01");return minor;
        } catch(ArithmeticException invalid) {throw new ApiException(400,"Invalid price");}
    }

    static void role(JsonObject actor,String expected) {
        if(!expected.equals(str(actor,"role",""))) throw new ApiException(403,"This action requires a "+expected.toLowerCase(Locale.ROOT)+" account");
    }
    private void event(String actor,String action) throws SQLException { execute("INSERT INTO activity_events VALUES(?,?,?,?)",uuid(),actor,action,now()); }

    private int execute(String sql,Object... args) throws SQLException {
        try(PreparedStatement statement=db.prepareStatement(sql)) { bind(statement,args); statement.execute(); return statement.getUpdateCount(); }
    }
    private JsonArray rows(String sql,Object... args) throws SQLException {
        try(PreparedStatement statement=db.prepareStatement(sql)) {
            bind(statement,args); try(ResultSet result=statement.executeQuery()) {
                JsonArray rows=new JsonArray(); ResultSetMetaData metadata=result.getMetaData();
                while(result.next()) {
                    JsonObject row=new JsonObject();
                    for(int i=1;i<=metadata.getColumnCount();i++) {
                        String key=metadata.getColumnLabel(i); Object value=result.getObject(i);
                        if(value==null) row.add(key,JsonNull.INSTANCE);
                        else if(BOOLEAN_COLUMNS.contains(key)) row.addProperty(key,result.getBoolean(i));
                        else if(value instanceof Number) row.addProperty(key,(Number)value);
                        else row.addProperty(key,value.toString());
                    }
                    rows.add(row);
                }
                return rows;
            }
        }
    }
    private JsonObject one(String sql,Object... args) throws SQLException {
        JsonArray values=rows(sql,args); return values.isEmpty()?null:values.get(0).getAsJsonObject();
    }
    private static void bind(PreparedStatement statement,Object[] args) throws SQLException {
        for(int i=0;i<args.length;i++) statement.setObject(i+1,args[i]);
    }
    static String str(JsonObject input,String key,String fallback) {
        if(input==null || !input.has(key) || input.get(key).isJsonNull()) return fallback;
        JsonElement value=input.get(key);
        if(!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) throw new ApiException(400,key+" must be text");
        return value.getAsString();
    }
    static String required(JsonObject input,String key,int max) {
        String value=str(input,key,"").trim();
        if(value.isEmpty() || value.length()>max) throw new ApiException(400,key+" is required and must be at most "+max+" characters");
        return value;
    }
    static String uuid(){return UUID.randomUUID().toString();}
    static long now(){return System.currentTimeMillis();}
    private static String normalize(String email){return email.trim().toLowerCase(Locale.ROOT);}
    private static void validateCredentials(String email,String password) {
        if(email.length()>254 || !email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) throw new ApiException(400,"Enter a valid email");
        if(password.length()<8 || password.length()>1024) throw new ApiException(400,"Password must contain 8 to 1024 characters");
    }
    @Override public synchronized void close() throws SQLException { db.close(); }
}
