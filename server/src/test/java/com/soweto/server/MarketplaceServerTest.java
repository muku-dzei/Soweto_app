package com.soweto.server;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.Duration;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.*;

/** Exercises the public HTTP boundary against real, temporary SQLite databases. */
public class MarketplaceServerTest {
    @Rule public TemporaryFolder temporary = new TemporaryFolder();
    private static final Gson JSON = new Gson();
    private static final String PASSWORD = "Testing-market-123!";
    private static final Map<String, String> ADMIN_ENV = Map.of(
            "MARKET_ADMIN_EMAIL", "admin@example.test", "MARKET_ADMIN_PASSWORD", PASSWORD);
    private MarketplaceServer server;
    private Path database;
    private URI base;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    @Before public void start() throws Exception {
        database = temporary.newFolder().toPath().resolve("market.sqlite");
        startServer(ADMIN_ENV);
    }

    @After public void stop() throws Exception { if (server != null) server.close(); }

    private void startServer(Map<String, String> environment) throws Exception {
        server = new MarketplaceServer(database, new InetSocketAddress("127.0.0.1", 0), environment);
        server.start();
        base = URI.create("http://127.0.0.1:" + server.getPort() + "/api/v1/");
    }

    @Test public void publishedListingAppearsToIndependentCustomerClient() throws Exception {
        Session vendor=register("SELLER","phone-a@example.test","Phone A store");
        Session buyer=register("CUSTOMER","phone-b@example.test","Phone B customer");
        Map<String,Object> listing=product("cross-phone-listing","Shared phone listing",65,8);
        ok(201,call("POST","products",vendor.token,listing));
        HttpClient secondPhone=HttpClient.newHttpClient();
        HttpRequest refresh=HttpRequest.newBuilder(base.resolve("catalog"))
                .header("Authorization","Bearer "+buyer.token).GET().build();
        HttpResponse<String> first=secondPhone.send(refresh,HttpResponse.BodyHandlers.ofString());
        assertEquals(200,first.statusCode());
        JsonArray catalog=JsonParser.parseString(first.body()).getAsJsonObject().getAsJsonArray("products");
        assertTrue(catalog.asList().stream().anyMatch(p->"cross-phone-listing".equals(p.getAsJsonObject().get("id").getAsString())));
        listing.put("title","Updated from vendor phone");listing.put("stockQuantity",5);
        ok(200,call("PUT","products/cross-phone-listing",vendor.token,listing));
        HttpResponse<String> updated=secondPhone.send(refresh,HttpResponse.BodyHandlers.ofString());
        assertTrue(updated.body().contains("Updated from vendor phone"));
        ok(200,call("DELETE","products/cross-phone-listing",vendor.token,null));
        HttpResponse<String> removed=secondPhone.send(refresh,HttpResponse.BodyHandlers.ofString());
        assertFalse(removed.body().contains("cross-phone-listing"));
    }

    @Test public void authenticationUsesSanitizedAccountsAndRevocableSessions() throws Exception {
        error(401, call("GET", "auth/me", null, null));
        Session seller = register("SELLER", "  Seller@Example.test  ", "A Maker");
        assertEquals("seller@example.test", seller.account.get("normalizedEmail").getAsString());
        assertEquals("SELLER", seller.account.get("role").getAsString());
        assertFalse(seller.account.get("verified").getAsBoolean());
        assertSanitized(seller.account);
        assertEquals(seller.id(), ok(200, call("GET", "auth/me", seller.token, null)).get("accountId").getAsString());
        error(409, call("POST", "auth/register", null, account("SELLER", "seller@example.test", "Other")));
        error(401, call("POST", "auth/login", null, map("role", "SELLER", "email", "seller@example.test", "password", "incorrect")));
        Response mismatch = call("POST", "auth/login", null, map("role", "CUSTOMER", "email", "seller@example.test", "password", PASSWORD));
        assertTrue(mismatch.status == 401 || mismatch.status == 403);
        error(403, call("POST", "auth/register", null, account("ADMIN", "rogue@example.test", "Rogue")));
        Session signedIn = login("SELLER", "seller@example.test");
        assertSanitized(signedIn.account);
        Response logout = call("POST", "auth/logout", signedIn.token, map());
        assertTrue(logout.status == 200 || logout.status == 204);
        error(401, call("GET", "auth/me", signedIn.token, null));
        assertEquals(200, call("GET", "auth/me", seller.token, null).status);
    }

    @Test public void sameEmailSignsInAsSeparateCustomerAndVendor() throws Exception {
        Session buyer = register("CUSTOMER", "shared@example.test", "Buyer");
        Map<String, Object> vendorSignup = account("SELLER", " SHARED@example.test ", "Vendor");
        vendorSignup.put("password", "Different-vendor-password!");
        JsonObject registered = ok(201, call("POST", "auth/register", null, vendorSignup));
        String vendorId = registered.getAsJsonObject("account").get("accountId").getAsString();

        assertNotEquals(buyer.id(), vendorId);
        assertEquals(buyer.id(), login("CUSTOMER", "shared@example.test").id());
        JsonObject vendorLogin = ok(200, call("POST", "auth/login", null, map("role", "SELLER",
                "email", "shared@example.test", "password", "Different-vendor-password!")));
        assertEquals(vendorId, vendorLogin.getAsJsonObject("account").get("accountId").getAsString());
        error(401, call("POST", "auth/login", null, map("role", "SELLER", "email", "shared@example.test", "password", PASSWORD)));
        error(409, call("POST", "auth/register", null, vendorSignup));
        error(409, call("POST", "auth/register", null, account("CUSTOMER", "admin@example.test", "Other")));
    }

    @Test public void listingCrudDerivesOwnershipAndKeepsDraftsPrivate() throws Exception {
        Session seller = register("SELLER", "one@example.test", "First Shop");
        Session other = register("SELLER", "two@example.test", "Second Shop");
        Session buyer = register("CUSTOMER", "buyer@example.test", "Customer");
        Map<String, Object> draft = product("draft-one", "Groundnuts", 12.50, 4);
        draft.put("isDraft", true); draft.put("listingStatus", "DRAFT");
        draft.put("sellerAccountId", other.id()); draft.put("priceUnit", "kg");
        JsonObject saved = ok(201, call("POST", "products", seller.token, draft));
        String id = saved.get("id").getAsString();
        assertEquals(seller.id(), saved.get("sellerAccountId").getAsString());
        assertEquals("kg", saved.get("priceUnit").getAsString());
        assertEquals(0, catalog().size());
        assertEquals(1, array(200, call("GET", "products/mine", seller.token, null)).size());
        assertEquals(0, array(200, call("GET", "products/mine", other.token, null)).size());
        error(404, call("GET", "products/" + id, null, null));
        assertEquals(200, call("GET", "products/" + id, seller.token, null).status);
        error(403, call("PUT", "products/" + id, other.token, product(id, "Stolen", 1, 5)));
        error(403, call("DELETE", "products/" + id, other.token, null));
        error(403, call("POST", "products", buyer.token, product("customer-item", "Forbidden", 1, 1)));
        Map<String, Object> live = product(id, "Groundnuts updated", 15, 3);
        live.put("priceUnit", "bag");
        ok(200, call("PUT", "products/" + id, seller.token, live));
        assertEquals(1, catalog().size());
        assertEquals("bag", catalog().get(0).getAsJsonObject().get("priceUnit").getAsString());
        Map<String, Object> noStock = product("none", "Unavailable", 5, 0);
        ok(201, call("POST", "products", seller.token, noStock));
        assertEquals(1, catalog().size());
        Response deleted = call("DELETE", "products/" + id, seller.token, null);
        assertTrue(deleted.status == 200 || deleted.status == 204);
        assertEquals(0, catalog().size());
        error(404, call("GET", "products/" + id, seller.token, null));
    }

    @Test public void staleMetadataEditCannotRestoreStockSoldByAnotherClient() throws Exception {
        Session seller = register("SELLER", "seller@example.test", "Store");
        Session buyer = register("CUSTOMER", "buyer@example.test", "Buyer");
        JsonObject created = ok(201, call("POST", "products", seller.token, product("stale-edit", "Harvest", 12, 5)));
        String id = created.get("id").getAsString();
        long initialVersion = created.get("updatedAt").getAsLong();
        ok(201, call("POST", "orders", buyer.token, order("stock-during-edit", "PICKUP", item(id, 3))));
        Map<String, Object> stale = product(id, "Edited description", 12, 5);
        stale.put("expectedUpdatedAt", initialVersion);
        error(409, call("PUT", "products/" + id, seller.token, stale));
        JsonObject current = ok(200, call("GET", "products/" + id, seller.token, null));
        assertEquals(2, current.get("stockQuantity").getAsInt());
        long freshVersion = current.get("updatedAt").getAsLong();
        assertTrue("Inventory revisions must advance even within one millisecond", freshVersion > initialVersion);
        Map<String, Object> fresh = product(id, "Edited description", 12, 2);
        fresh.put("expectedUpdatedAt", freshVersion);
        JsonObject updated = ok(200, call("PUT", "products/" + id, seller.token, fresh));
        assertEquals("Edited description", updated.get("title").getAsString());
        assertEquals(2, updated.get("stockQuantity").getAsInt());
        assertTrue(updated.get("updatedAt").getAsLong() > freshVersion);
    }

    @Test public void accountsTokensListingsAndOrdersSurviveLegacySchemaUpgrade() throws Exception {
        Session seller = register("SELLER", "seller@example.test", "Durable Store");
        Session buyer = register("CUSTOMER", "buyer@example.test", "Durable Buyer");
        String productId = create(seller, "durable", 36.50, 5);
        JsonObject order = ok(201, call("POST", "orders", buyer.token, order("restart-order", "PICKUP", item(productId, 2))));
        String orderId = order.getAsJsonObject("order").get("orderId").getAsString();
        server.close();
        server = null;
        // Recreate the account schema from the original server while keeping its populated dependents.
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + database);
             var statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys=OFF");
            statement.execute("CREATE TABLE legacy_accounts(accountId TEXT PRIMARY KEY,"
                    + "normalizedEmail TEXT NOT NULL UNIQUE,displayName TEXT NOT NULL,role TEXT NOT NULL,"
                    + "storeName TEXT,verified INTEGER NOT NULL DEFAULT 0,passwordSalt TEXT NOT NULL,"
                    + "passwordHash TEXT NOT NULL,createdAt INTEGER NOT NULL)");
            statement.execute("INSERT INTO legacy_accounts SELECT * FROM accounts");
            statement.execute("DROP TABLE accounts");
            statement.execute("ALTER TABLE legacy_accounts RENAME TO accounts");
            statement.execute("PRAGMA user_version=1");
        }
        startServer(Map.of());
        assertNotEquals(buyer.id(), register("SELLER", "buyer@example.test", "Second role").id());
        assertEquals(buyer.id(), ok(200, call("GET", "auth/me", buyer.token, null)).get("accountId").getAsString());
        JsonObject fetched = ok(200, call("GET", "products/" + productId, null, null));
        assertEquals(3, fetched.get("stockQuantity").getAsInt());
        JsonObject orders = ok(200, call("GET", "orders", buyer.token, null));
        assertEquals(orderId, orders.getAsJsonArray("orders").get(0).getAsJsonObject().get("orderId").getAsString());
        assertEquals(7300, orders.getAsJsonArray("orders").get(0).getAsJsonObject().get("totalMinor").getAsLong());
        assertEquals(1, orders.getAsJsonArray("items").size());
        assertEquals("ADMIN", login("ADMIN", "admin@example.test").account.get("role").getAsString());
    }

    @Test public void competingCustomerClientsCannotOversellOneRemainingUnit() throws Exception {
        Session seller = register("SELLER", "seller@example.test", "Race Store");
        Session first = register("CUSTOMER", "first@example.test", "First Buyer");
        Session second = register("CUSTOMER", "second@example.test", "Second Buyer");
        String id = create(seller, "only-one", 25, 1);
        CountDownLatch ready = new CountDownLatch(2); CountDownLatch go = new CountDownLatch(1);
        CompletableFuture<Response> left = competing(first, id, ready, go);
        CompletableFuture<Response> right = competing(second, id, ready, go);
        assertTrue(ready.await(5, TimeUnit.SECONDS)); go.countDown();
        Response a = left.get(15, TimeUnit.SECONDS), b = right.get(15, TimeUnit.SECONDS);
        assertTrue("Exactly one checkout succeeds: " + a.status + "," + b.status,
                a.status == 201 && b.status == 409 || a.status == 409 && b.status == 201);
        assertEquals(0, ok(200, call("GET", "products/" + id, seller.token, null)).get("stockQuantity").getAsInt());
        assertEquals(0, catalog().size());
        int orderCount = ok(200, call("GET", "orders", first.token, null)).getAsJsonArray("orders").size()
                + ok(200, call("GET", "orders", second.token, null)).getAsJsonArray("orders").size();
        assertEquals(1, orderCount);
    }

    private CompletableFuture<Response> competing(Session session, String productId, CountDownLatch ready, CountDownLatch go) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                ready.countDown(); assertTrue(go.await(5, TimeUnit.SECONDS));
                return call(HttpClient.newHttpClient(), "POST", "orders", session.token,
                        order("race-" + session.id(), "PICKUP", item(productId, 1)));
            } catch (Exception error) { throw new RuntimeException(error); }
        });
    }

    @Test public void invalidMixedOrderRollsBackAllStockAndUsesAuthoritativePrices() throws Exception {
        Session seller = register("SELLER", "seller@example.test", "Store");
        Session buyer = register("CUSTOMER", "buyer@example.test", "Buyer");
        String good = create(seller, "good", 12.34, 3);
        String scarce = create(seller, "scarce", 7, 1);
        error(409, call("POST", "orders", buyer.token, order("rollback", "PICKUP", item(good, 2), item(scarce, 2))));
        assertEquals(3, ok(200, call("GET", "products/" + good, seller.token, null)).get("stockQuantity").getAsInt());
        assertEquals(0, ok(200, call("GET", "orders", buyer.token, null)).getAsJsonArray("orders").size());
        Map<String, Object> forged = order("valid", "DELIVERY", item(good, 2));
        forged.put("customerAccountId", seller.id()); forged.put("totalMinor", 1);
        JsonObject placed = ok(201, call("POST", "orders", buyer.token, forged));
        JsonObject persisted = placed.getAsJsonObject("order");
        assertEquals(buyer.id(), persisted.get("customerAccountId").getAsString());
        assertEquals(2468, persisted.get("subtotalMinor").getAsLong());
        assertEquals(2500, persisted.get("deliveryFeeMinor").getAsLong());
        assertEquals(4968, persisted.get("totalMinor").getAsLong());
        error(403, call("POST", "orders", seller.token, order("vendor-order", "PICKUP", item(good, 1))));
    }

    @Test public void checkoutRequestIdReplaysOneOrderAndRejectsChangedPayload() throws Exception {
        Session seller = register("SELLER", "seller@example.test", "Store");
        Session buyer = register("CUSTOMER", "buyer@example.test", "Buyer");
        String id = create(seller, "retry", 9, 3);
        Map<String, Object> request = order("same-request", "PICKUP", item(id, 1));
        JsonObject first = ok(201, call("POST", "orders", buyer.token, request));
        Response replay = call("POST", "orders", buyer.token, request);
        assertTrue(replay.status == 200 || replay.status == 201);
        assertEquals(first.getAsJsonObject("order").get("orderId"), replay.object().getAsJsonObject("order").get("orderId"));
        assertEquals(2, ok(200, call("GET", "products/" + id, seller.token, null)).get("stockQuantity").getAsInt());
        assertEquals(1, ok(200, call("GET", "orders", buyer.token, null)).getAsJsonArray("orders").size());
        error(409, call("POST", "orders", buyer.token, order("same-request", "PICKUP", item(id, 2))));
    }

    @Test public void vendorStatusChangesAreOwnedAndCustomerSeesLeastAdvancedItem() throws Exception {
        Session seller = register("SELLER", "seller@example.test", "First Store");
        Session other = register("SELLER", "other@example.test", "Other Store");
        Session buyer = register("CUSTOMER", "buyer@example.test", "Buyer");
        Session outsider = register("CUSTOMER", "outsider@example.test", "Outsider");
        String one = create(seller, "one", 10, 2), two = create(other, "two", 20, 2);
        JsonObject order = ok(201, call("POST", "orders", buyer.token, order("status-order", "PICKUP", item(one, 1), item(two, 1))));
        String firstItem = itemFor(order.getAsJsonArray("items"), one).get("orderItemId").getAsString();
        String secondItem = itemFor(order.getAsJsonArray("items"), two).get("orderItemId").getAsString();
        assertEquals(1, ok(200, call("GET", "orders", seller.token, null)).getAsJsonArray("items").size());
        assertEquals(0, ok(200, call("GET", "orders", outsider.token, null)).getAsJsonArray("orders").size());
        error(403, call("PUT", "order-items/" + firstItem + "/status", other.token, map("status", "ACCEPTED")));
        error(403, call("PUT", "order-items/" + firstItem + "/status", buyer.token, map("status", "ACCEPTED")));
        Response skipped = call("PUT", "order-items/" + firstItem + "/status", seller.token, map("status", "COMPLETED"));
        assertTrue(skipped.status == 400 || skipped.status == 409);
        complete(seller, firstItem);
        JsonObject partially = ok(200, call("GET", "orders", buyer.token, null));
        assertEquals("PLACED", partially.getAsJsonArray("orders").get(0).getAsJsonObject().get("status").getAsString());
        assertEquals("COMPLETED", itemFor(partially.getAsJsonArray("items"), one).get("vendorStatus").getAsString());
        complete(other, secondItem);
        assertEquals("COMPLETED", ok(200, call("GET", "orders", buyer.token, null)).getAsJsonArray("orders").get(0).getAsJsonObject().get("status").getAsString());
    }

    @Test public void reviewsRequireCompletedOwnedPurchaseAndAreUniquePerCustomerProduct() throws Exception {
        Session seller = register("SELLER", "seller@example.test", "Store");
        Session buyer = register("CUSTOMER", "buyer@example.test", "Buyer Name");
        Session other = register("CUSTOMER", "other@example.test", "Other Buyer");
        String id = create(seller, "reviewed", 15, 5);
        JsonObject placed = ok(201, call("POST", "orders", buyer.token, order("review-order", "PICKUP", item(id, 1))));
        String orderItem = placed.getAsJsonArray("items").get(0).getAsJsonObject().get("orderItemId").getAsString();
        Map<String, Object> review = map("orderItemId", orderItem, "rating", 5, "comment", "Very good produce");
        error(409, call("POST", "reviews", buyer.token, review));
        complete(seller, orderItem);
        error(403, call("POST", "reviews", other.token, review));
        error(400, call("POST", "reviews", buyer.token, map("orderItemId", orderItem, "rating", 6, "comment", "Invalid")));
        JsonObject saved = ok(201, call("POST", "reviews", buyer.token, review));
        assertEquals(buyer.id(), saved.get("customerAccountId").getAsString());
        assertEquals(seller.id(), saved.get("vendorAccountId").getAsString());
        assertEquals("Buyer Name", saved.get("reviewerName").getAsString());
        error(409, call("POST", "reviews", buyer.token, review));
        JsonArray reviews = array(200, call("GET", "reviews?productId=" + id, null, null));
        assertEquals(1, reviews.size());
        assertEquals("Very good produce", reviews.get(0).getAsJsonObject().get("comment").getAsString());
        assertEquals(0, array(200, call("GET", "reviews?productId=missing", null, null)).size());
    }

    @Test public void configuredAdminControlsVerificationCategoriesAndReceivesAuditEvents() throws Exception {
        Session admin = login("ADMIN", "admin@example.test");
        Session seller = register("SELLER", "seller@example.test", "Store");
        Session buyer = register("CUSTOMER", "buyer@example.test", "Buyer");
        error(401, call("GET", "admin/overview", null, null));
        error(403, call("GET", "admin/overview", buyer.token, null));
        error(403, call("POST", "admin/categories", seller.token, map("name", "Produce")));
        Response verified = call("PUT", "admin/sellers/" + seller.id() + "/verification", admin.token, map("verified", true));
        assertEquals(200, verified.status);
        JsonObject vendor = ok(200, call("GET", "vendors/" + seller.id(), null, null));
        assertTrue(vendor.get("verified").getAsBoolean());
        assertFalse(vendor.has("normalizedEmail")); assertFalse(vendor.has("email"));
        assertEquals(seller.id(), vendor.get("accountId").getAsString());
        JsonObject category = ok(201, call("POST", "admin/categories", admin.token, map("name", "Seasonal crops")));
        String categoryId = category.get("categoryId").getAsString();
        JsonObject overview = ok(200, call("GET", "admin/overview", admin.token, null));
        assertTrue(overview.getAsJsonArray("accounts").size() >= 3);
        for (JsonElement account : overview.getAsJsonArray("accounts")) assertSanitized(account.getAsJsonObject());
        assertTrue(overview.getAsJsonArray("events").size() >= 2);
        assertTrue(containsId(ok(200, call("GET", "catalog", null, null)).getAsJsonArray("categories"), "categoryId", categoryId));
        Response removed = call("DELETE", "admin/categories/" + categoryId, admin.token, null);
        assertTrue(removed.status == 200 || removed.status == 204);
        assertFalse(containsId(ok(200, call("GET", "catalog", null, null)).getAsJsonArray("categories"), "categoryId", categoryId));
    }

    @Test public void nullVerificationDoesNotRevokeAnExistingVerification() throws Exception {
        Session admin = login("ADMIN", "admin@example.test");
        Session seller = register("SELLER", "seller@example.test", "Store");
        assertEquals(200, call("PUT", "admin/sellers/" + seller.id() + "/verification", admin.token,
                map("verified", true)).status);
        // Raw JSON preserves explicit null; Gson's default map serializer omits null values.
        HttpResponse<String> invalid = http.send(HttpRequest.newBuilder(
                        base.resolve("admin/sellers/" + seller.id() + "/verification"))
                .header("Authorization", "Bearer " + admin.token).header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString("{\"verified\":null}")).build(), HttpResponse.BodyHandlers.ofString());
        error(400, new Response(invalid.statusCode(), invalid.body()));
        assertTrue(ok(200, call("GET", "vendors/" + seller.id(), null, null)).get("verified").getAsBoolean());
    }

    @Test public void listingImageCanBeReadByAnotherClientAndUploadBoundsAreEnforced() throws Exception {
        Session seller = register("SELLER", "seller@example.test", "Store");
        byte[] image = Base64.getDecoder().decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aagAAAABJRU5ErkJggg==");
        JsonObject saved = ok(201, call("POST", "images", seller.token,
                map("base64", Base64.getEncoder().encodeToString(image), "mimeType", "image/png")));
        String relative = saved.get("imageUrl").getAsString();
        assertTrue("Shared image is a relative API URL", relative.startsWith("/api/v1/images/"));
        HttpResponse<byte[]> downloaded = HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(base.resolve(relative)).GET().build(), HttpResponse.BodyHandlers.ofByteArray());
        assertEquals(200, downloaded.statusCode());
        assertArrayEquals(image, downloaded.body());
        assertTrue(downloaded.headers().firstValue("Content-Type").orElse("").startsWith("image/png"));
        error(401, call("POST", "images", null, map("base64", "YQ==", "mimeType", "image/png")));
        error(400, call("POST", "images", seller.token, map("base64", "YQ==", "mimeType", "text/html")));
        error(400, call("POST", "images", seller.token, map("base64", "not base64!", "mimeType", "image/png")));
        byte[] tooLarge = new byte[2 * 1024 * 1024 + 1];
        error(413, call("POST", "images", seller.token, map("base64", Base64.getEncoder().encodeToString(tooLarge), "mimeType", "image/png")));
    }

    private void complete(Session seller, String itemId) throws Exception {
        for (String state : new String[]{"ACCEPTED", "READY", "COMPLETED"})
            assertEquals(200, call("PUT", "order-items/" + itemId + "/status", seller.token, map("status", state)).status);
    }

    private Session register(String role, String email, String name) throws Exception {
        JsonObject response = ok(201, call("POST", "auth/register", null, account(role, email, name)));
        return new Session(response.get("token").getAsString(), response.getAsJsonObject("account"));
    }

    private Session login(String role, String email) throws Exception {
        JsonObject response = ok(200, call("POST", "auth/login", null,
                map("role", role, "email", email, "password", PASSWORD)));
        return new Session(response.get("token").getAsString(), response.getAsJsonObject("account"));
    }

    private String create(Session seller, String id, double price, int stock) throws Exception {
        return ok(201, call("POST", "products", seller.token, product(id, id + " product", price, stock))).get("id").getAsString();
    }

    private JsonArray catalog() throws Exception { return ok(200, call("GET", "catalog", null, null)).getAsJsonArray("products"); }

    private static Map<String, Object> account(String role, String email, String name) {
        return map("role", role, "email", email, "password", PASSWORD, "displayName", name, "storeName", name + " store");
    }

    private static Map<String, Object> product(String id, String title, double price, int stock) {
        return map("id", id, "title", title, "description", "Fresh locally grown goods", "category", "Food",
                "price", price, "priceUnit", "piece", "currency", "ZMW", "stockQuantity", stock,
                "listingStatus", "LIVE", "isDraft", false, "pickupEnabled", true, "deliveryEnabled", true,
                "openingHour", 0, "closingHour", 23, "sellerLocation", "Soweto Lusaka", "imageUrl", "");
    }

    @SafeVarargs private static Map<String, Object> order(String requestId, String method, Map<String, Object>... items) {
        return map("requestId", requestId, "items", items, "fulfillmentMethod", method,
                "deliveryAddress", "23 Market Road, Lusaka", "sellerNotes", "Please pack carefully", "paymentMethod", "CASH_SIMULATED");
    }

    private static Map<String, Object> item(String productId, int quantity) { return map("productId", productId, "quantity", quantity); }

    private static Map<String, Object> map(Object... pairs) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) map.put((String) pairs[i], pairs[i + 1]);
        return map;
    }

    private Response call(String method, String path, String token, Object body) throws Exception { return call(http, method, path, token, body); }

    private Response call(HttpClient client, String method, String path, String token, Object body) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(base.resolve(path)).timeout(Duration.ofSeconds(15));
        if (token != null) request.header("Authorization", "Bearer " + token);
        if (body != null) request.header("Content-Type", "application/json");
        request.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(JSON.toJson(body)));
        HttpResponse<String> response = client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        return new Response(response.statusCode(), response.body());
    }

    private static JsonObject ok(int status, Response response) {
        assertEquals(response.body, status, response.status);
        return response.object();
    }

    private static JsonArray array(int status, Response response) {
        assertEquals(response.body, status, response.status);
        return JsonParser.parseString(response.body).getAsJsonArray();
    }

    private static void error(int status, Response response) {
        assertEquals(response.body, status, response.status);
        assertTrue("Stable JSON error contains message: " + response.body, response.object().has("message"));
    }

    private static void assertSanitized(JsonObject account) {
        for (String name : account.keySet()) assertFalse("Private account field: " + name,
                name.toLowerCase().contains("password") || name.toLowerCase().contains("salt") || name.toLowerCase().contains("hash"));
    }

    private static JsonObject itemFor(JsonArray items, String productId) {
        for (JsonElement item : items) if (productId.equals(item.getAsJsonObject().get("productId").getAsString())) return item.getAsJsonObject();
        throw new AssertionError("Order item missing for " + productId);
    }

    private static boolean containsId(JsonArray values, String field, String id) {
        for (JsonElement value : values) if (id.equals(value.getAsJsonObject().get(field).getAsString())) return true;
        return false;
    }

    private record Session(String token, JsonObject account) { String id() { return account.get("accountId").getAsString(); } }
    private record Response(int status, String body) { JsonObject object() { return JsonParser.parseString(body).getAsJsonObject(); } }
}
