package com.example.sowetomarketplace;

import static org.junit.Assert.*;

import android.os.Looper;
import androidx.room.Room;
import com.example.sowetomarketplace.data.local.*;
import com.example.sowetomarketplace.data.model.UserSession;
import com.example.sowetomarketplace.data.remote.RemoteConfig;
import com.example.sowetomarketplace.data.repo.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class) @Config(sdk = 34)
public class ConnectedRepositoriesTest {
    private AppDatabase db;
    private FailureServer server;
    @Before public void setup() throws Exception {
        RemoteConfig.initialize(RuntimeEnvironment.getApplication());
        server = new FailureServer();
        RemoteConfig.select("http://127.0.0.1:" + server.port(), true);
        RemoteConfig.setToken("test-session");
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase.class)
                .allowMainThreadQueries().build();
    }
    @After public void cleanup() throws Exception {
        UserSession.get().logout(); RemoteConfig.select("", true);
        db.close(); server.close();
    }

    @Test public void connectedAdminFailureNeverMutatesLocalVerificationOrBootstraps() throws Exception {
        AccountEntity admin = account("admin", "ADMIN"); account("seller", "SELLER");
        UserSession.get().authenticate(admin);
        RemoteConfig.setToken("test-session");
        AdminRepository repository = new AdminRepository(db);
        RepositoryResult<Boolean> result = await(callback -> repository.setVerified("seller", true, callback));
        assertFalse("A failed connected request must not succeed locally", result.isSuccess());
        assertFalse(db.accountDao().byId("seller").verified);
        RepositoryResult<AccountEntity> setup = await(callback -> repository.setupFirstAdmin(
                "newadmin@example.com", "local-setup-pass", "Admin", callback));
        assertFalse(setup.isSuccess());
    }

    @Test public void connectedReviewFailureNeverCreatesLocalReview() throws Exception {
        AccountEntity buyer = account("buyer", "CUSTOMER");
        seedOrder(); UserSession.get().authenticate(buyer); RemoteConfig.setToken("test-session");
        RepositoryResult<ReviewEntity> result = await(callback -> new ReviewRepository(db).submit("item", 4, "Fresh", callback));
        assertFalse("A failed shared review must not become a local review", result.isSuccess());
        assertTrue(db.reviewDao().allSync().isEmpty());
    }

    @Test public void connectedOrderFailureNeverAdvancesLocalStatus() throws Exception {
        AccountEntity seller = account("seller", "SELLER");
        seedOrder(); db.orderDao().updateVendorStatus("seller", "item", "PLACED");
        UserSession.get().authenticate(seller); RemoteConfig.setToken("test-session");
        RepositoryResult<Boolean> result = await(callback -> new OrderRepository(db).advanceItem("item", callback));
        assertFalse("Failed shared status updates must not mutate the local cache", result.isSuccess());
        assertEquals("PLACED", db.orderDao().itemById("item").vendorStatus);
    }

    @Test public void connectedReviewCachesServerResponseWithoutSendingActorOrProduct() throws Exception {
        server.healthy = true;
        UserSession.get().authenticate(account("buyer", "CUSTOMER")); RemoteConfig.setToken("test-session");
        RepositoryResult<ReviewEntity> result = await(callback -> new ReviewRepository(db).submit("item", 4, "Fresh", callback));
        assertTrue(result.message, result.isSuccess());
        assertEquals("server-review", result.value.reviewId);
        assertEquals("buyer", db.reviewDao().allSync().get(0).customerAccountId);
        assertTrue(server.lastBody.contains("orderItemId"));
        assertFalse(server.lastBody.contains("customerAccountId"));
        assertFalse(server.lastBody.contains("productId"));
    }

    @Test public void connectedAdminRefreshesAuthoritativeAccountsAndCategories() throws Exception {
        server.healthy = true;
        UserSession.get().authenticate(account("admin", "ADMIN")); account("seller", "SELLER");
        RemoteConfig.setToken("test-session");
        RepositoryResult<Boolean> result = await(callback -> new AdminRepository(db).setVerified("seller", true, callback));
        assertTrue(result.message, result.isSuccess());
        assertTrue(db.accountDao().byId("seller").verified);
        assertEquals("Produce", db.categoryDao().allSync().get(0).name);
        assertEquals("GET /api/v1/admin/overview", server.lastRoute);
    }

    @Test public void connectedStatusCachesServerAggregateBeforeReportingSuccess() throws Exception {
        server.healthy = true;
        seedOrder(); db.orderDao().updateVendorStatus("seller", "item", "PLACED");
        db.orderDao().updateOrderStatus("order", "PLACED");
        UserSession.get().authenticate(account("seller", "SELLER")); RemoteConfig.setToken("test-session");
        RepositoryResult<Boolean> result = await(callback -> new OrderRepository(db).advanceItem("item", callback));
        assertTrue(result.message, result.isSuccess());
        assertEquals("ACCEPTED", db.orderDao().itemById("item").vendorStatus);
        assertEquals("ACCEPTED", db.orderDao().orderById("order").status);
        assertEquals("GET /api/v1/orders", server.lastRoute);
    }

    @Test public void connectedStatusKeepsNewerGetResponseWhenAnotherClientAdvances() throws Exception {
        server.healthy = true; server.orderStatus = "READY";
        seedOrder(); db.orderDao().updateVendorStatus("seller", "item", "PLACED");
        UserSession.get().authenticate(account("seller", "SELLER")); RemoteConfig.setToken("test-session");
        RepositoryResult<Boolean> result = await(callback -> new OrderRepository(db).advanceItem("item", callback));
        assertTrue(result.message, result.isSuccess());
        assertEquals("READY", db.orderDao().itemById("item").vendorStatus);
        assertEquals("READY", db.orderDao().orderById("order").status);
    }

    @Test public void orderFeedsClearWhenCustomerChangesWithoutDatabaseMutation() throws Exception {
        RemoteConfig.select("", true);
        seedOrder();
        AccountEntity buyer = account("buyer", "CUSTOMER");
        AccountEntity other = account("other", "CUSTOMER");
        UserSession.get().authenticate(buyer);
        androidx.lifecycle.LiveData<java.util.List<OrderItemEntity>> items = new OrderRepository(db).customerItems("buyer");
        androidx.lifecycle.Observer<java.util.List<OrderItemEntity>> observer = rows -> {};
        items.observeForever(observer);
        try {
            awaitValue(() -> items.getValue() != null && items.getValue().size() == 1);
            UserSession.get().authenticate(other);
            awaitValue(() -> items.getValue() != null && items.getValue().isEmpty());
        } finally { items.removeObserver(observer); }
    }

    private void seedOrder() {
        db.orderDao().insert(new DemoOrderEntity("order", "buyer", "PICKUP", null, "", "SIMULATED",
                1000, 0, 1000, 1, 1, "COMPLETED"));
        db.orderDao().insertItems(Collections.singletonList(new OrderItemEntity("item", "order", "product",
                "seller", "Maize", 1000, 1, "COMPLETED")));
    }
    private AccountEntity account(String id, String role) {
        AccountEntity entity = new AccountEntity(id, id + "@example.com", id, role, id + " Store", "", "", 1);
        db.accountDao().insert(entity); return entity;
    }
    private interface Operation<T> { void run(Consumer<RepositoryResult<T>> callback); }
    private <T> RepositoryResult<T> await(Operation<T> operation) throws Exception {
        AtomicReference<RepositoryResult<T>> result = new AtomicReference<>();
        operation.run(result::set); awaitValue(() -> result.get() != null); return result.get();
    }
    private void awaitValue(BooleanSupplier ready) throws Exception {
        long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(10);
        while (!ready.getAsBoolean() && System.nanoTime() < deadline) {
            shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(10);
        }
        assertTrue("Repository callback did not complete", ready.getAsBoolean());
    }

    /** Real HTTP failure exercises repository routing without an optional test dependency. */
    private static final class FailureServer implements AutoCloseable {
        private final ServerSocket listener = new ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"));
        private final Thread worker;
        private volatile boolean running = true;
        volatile boolean healthy;
        volatile String orderStatus = "ACCEPTED";
        volatile String lastRoute = "", lastBody = "";
        FailureServer() throws IOException {
            worker = new Thread(() -> {
                while (running) try (Socket client = listener.accept()) {
                    client.setSoTimeout(2000);
                    BufferedReader reader = new BufferedReader(new InputStreamReader(client.getInputStream(), StandardCharsets.UTF_8));
                    String requestLine = reader.readLine();
                    if (requestLine == null) continue;
                    String[] request = requestLine.split(" ");
                    lastRoute = request[0] + " " + request[1];
                    String line; int length = 0;
                    while ((line = reader.readLine()) != null && !line.isEmpty()) {
                        if (line.toLowerCase(java.util.Locale.ROOT).startsWith("content-length:")) length = Integer.parseInt(line.substring(15).trim());
                    }
                    StringBuilder payload = new StringBuilder();
                    for (int i = 0; i < length; i++) payload.append((char) reader.read());
                    lastBody = payload.toString();
                    byte[] body = response(request[1]).getBytes(StandardCharsets.UTF_8);
                    OutputStream out = client.getOutputStream();
                    out.write(("HTTP/1.1 " + (healthy ? "200 OK" : "503 Service Unavailable") + "\r\nContent-Type: application/json\r\nContent-Length: " + body.length + "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
                    out.write(body); out.flush();
                } catch (IOException closed) { if (!running) return; }
            }, "repository-http-test");
            worker.setDaemon(true); worker.start();
        }
        private String response(String path) {
            if (!healthy) return "{\"message\":\"Test server unavailable\"}";
            String item = "{\"orderItemId\":\"item\",\"orderId\":\"order\",\"productId\":\"product\",\"vendorAccountId\":\"seller\",\"titleSnapshot\":\"Maize\",\"unitPriceMinor\":1000,\"quantity\":1,\"vendorStatus\":\"ACCEPTED\"}";
            if (path.equals("/api/v1/reviews")) return "{\"reviewId\":\"server-review\",\"orderItemId\":\"item\",\"productId\":\"product\",\"vendorAccountId\":\"seller\",\"customerAccountId\":\"buyer\",\"reviewerName\":\"Buyer\",\"rating\":4,\"comment\":\"Fresh\",\"createdAt\":1}";
            if (path.startsWith("/api/v1/order-items/")) return item;
            if (path.equals("/api/v1/orders")) return ("{\"orders\":[{\"orderId\":\"order\",\"customerAccountId\":\"buyer\",\"status\":\"ACCEPTED\"}],\"items\":[" + item + "]}").replace("ACCEPTED", orderStatus);
            if (path.equals("/api/v1/admin/overview")) return "{\"accounts\":[{\"accountId\":\"seller\",\"normalizedEmail\":\"seller@example.com\",\"role\":\"SELLER\",\"verified\":true}],\"categories\":[{\"categoryId\":\"produce\",\"name\":\"Produce\"}],\"events\":[],\"products\":[]}";
            return "{}";
        }
        int port() { return listener.getLocalPort(); }
        @Override public void close() throws Exception { running = false; listener.close(); worker.join(2000); }
    }
}
