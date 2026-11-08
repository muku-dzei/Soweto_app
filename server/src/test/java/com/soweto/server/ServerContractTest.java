package com.soweto.server;

import static org.junit.Assert.*;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.util.Map;
import org.junit.Test;

public class ServerContractTest {
    @Test public void registrationCreatesAnAuthenticatedSanitizedAccount() throws Exception {
        try (MarketplaceServer server = new MarketplaceServer(Files.createTempDirectory("soweto-contract").resolve("market.db"), new InetSocketAddress("127.0.0.1", 0), Map.of())) {
            server.start();
            HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + server.getPort() + "/api/v1/auth/register"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"role\":\"CUSTOMER\",\"email\":\"customer@example.com\",\"password\":\"password123\",\"displayName\":\"Customer\"}"))
                .build();
            HttpResponse<String> response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
            assertEquals(response.body(), 201, response.statusCode());
            assertTrue(response.body().contains("\"token\""));
            assertFalse(response.body().contains("password"));
        }
    }
}
