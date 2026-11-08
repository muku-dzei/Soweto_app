package com.soweto.server;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.*;

/** Decimal bounds must be checked before BigDecimal can expand a hostile exponent. */
public class ServerValidationTest {
    @Rule public TemporaryFolder temporary = new TemporaryFolder();
    private MarketplaceServer server;
    private URI base;
    private String sellerToken;
    private final HttpClient http = HttpClient.newHttpClient();

    @Before public void start() throws Exception {
        server = new MarketplaceServer(temporary.newFolder().toPath().resolve("validation.sqlite"),
                new InetSocketAddress("127.0.0.1", 0), Map.of());
        server.start();
        base = URI.create("http://127.0.0.1:" + server.getPort() + "/api/v1/");
        sellerToken = register("SELLER", "seller@example.test");
    }

    @After public void stop() { if (server != null) server.close(); }

    @Test public void boundedPrecisionRejectsExcessiveDecimalBeforeRounding() throws Exception {
        HttpResponse<String> response = request("products", sellerToken,
                product("1.0000000000000000000000000000000000000000000000"));
        assertBadRequest(response);
    }

    @Test public void extremeTinyPriceCannotAllocateAnUnboundedPowerOfTen() throws Exception {
        assertBadRequest(request("products", sellerToken, product("1e-100000000")));
    }

    @Test public void extremeOrderQuantityIsAValidationError() throws Exception {
        HttpResponse<String> created = request("products", sellerToken, product("15.50"));
        assertEquals(created.body(), 201, created.statusCode());
        String id = JsonParser.parseString(created.body()).getAsJsonObject().get("id").getAsString();
        String customerToken = register("CUSTOMER", "customer@example.test");
        assertBadRequest(request("orders", customerToken,
                "{\"requestId\":\"extreme-quantity\",\"items\":[{\"productId\":\"" + id
                        + "\",\"quantity\":1e10000000}],\"fulfillmentMethod\":\"PICKUP\",\"paymentMethod\":\"CASH_SIMULATED\"}"));
    }

    @Test public void listingCanCloseAtMidnight() throws Exception {
        String body=product("15.50");
        HttpResponse<String> response=request("products",sellerToken,
                body.substring(0,body.length()-1)+",\"openingHour\":8,\"closingHour\":24}");
        assertEquals(response.body(),201,response.statusCode());
        assertEquals(24,JsonParser.parseString(response.body()).getAsJsonObject().get("closingHour").getAsInt());
    }

    @Test public void listingHoursMustCloseAfterOpening() throws Exception {
        String body=product("15.50");
        assertBadRequest(request("products",sellerToken,
                body.substring(0,body.length()-1)+",\"openingHour\":20,\"closingHour\":8}"));
    }

    private String register(String role, String email) throws Exception {
        HttpResponse<String> response = request("auth/register", null,
                "{\"role\":\"" + role + "\",\"email\":\"" + email
                        + "\",\"password\":\"Fixture-password-123!\",\"displayName\":\"Numeric validation fixture\",\"storeName\":\"Fixture store\"}");
        assertEquals(response.body(), 201, response.statusCode());
        return JsonParser.parseString(response.body()).getAsJsonObject().get("token").getAsString();
    }

    private static String product(String price) {
        return "{\"title\":\"Fresh food\",\"description\":\"Validation fixture\",\"category\":\"Food\",\"price\":"
                + price + ",\"stockQuantity\":10,\"priceUnit\":\"piece\",\"pickupEnabled\":true,\"deliveryEnabled\":true}";
    }

    private HttpResponse<String> request(String path, String token, String json) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(base.resolve(path)).timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(json));
        if (token != null) request.header("Authorization", "Bearer " + token);
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static void assertBadRequest(HttpResponse<String> response) {
        assertEquals(response.body(), 400, response.statusCode());
        JsonObject error = JsonParser.parseString(response.body()).getAsJsonObject();
        assertTrue(response.body(), error.has("message"));
    }
}
