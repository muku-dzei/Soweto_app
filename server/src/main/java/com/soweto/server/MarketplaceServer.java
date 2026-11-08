package com.soweto.server;

import com.google.gson.*;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/** Java 17 HTTP boundary. All actor identity and authorization come from server sessions. */
public final class MarketplaceServer implements AutoCloseable {
    private static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT).create();
    private final HttpServer server;
    private final MarketplaceStore store;
    private final ExecutorService workers = Executors.newFixedThreadPool(8);
    private final AtomicBoolean closed = new AtomicBoolean();

    public MarketplaceServer(Path database, InetSocketAddress bind, Map<String,String> environment) throws IOException, SQLException {
        store = new MarketplaceStore(database, environment);
        try {
            server = HttpServer.create(bind, 64);
            server.setExecutor(workers);
            server.createContext("/", this::handle);
        } catch(IOException | RuntimeException failure) { store.close(); workers.shutdownNow(); throw failure; }
    }

    public void start() { server.start(); }
    public int getPort() { return server.getAddress().getPort(); }

    private void handle(HttpExchange exchange) throws IOException {
        try { route(exchange); }
        catch(ApiException failure) { respond(exchange,failure.status,message(failure.getMessage())); }
        catch(JsonParseException | IllegalStateException | NumberFormatException failure) { respond(exchange,400,message("Invalid request data")); }
        catch(Exception failure) {
            System.err.println("Marketplace request failed: " + failure.getClass().getSimpleName());
            respond(exchange,500,message("Unable to complete the request"));
        }
        finally { exchange.close(); }
    }

    private void route(HttpExchange exchange) throws IOException, SQLException {
        String path=exchange.getRequestURI().getPath(), method=exchange.getRequestMethod();
        if((path.equals("/health") || path.equals("/api/v1/health")) && method.equals("GET")) {
            JsonObject health=new JsonObject();health.addProperty("status","healthy");health.addProperty("service","soweto-java-server");respond(exchange,200,health);return;
        }
        if(!path.startsWith("/api/v1/")) throw new ApiException(404,"Route not found");
        String route=path.substring("/api/v1/".length());
        String[] parts=route.split("/",-1);
        if(route.equals("auth/register") && method.equals("POST")) {respond(exchange,201,store.register(body(exchange,false)));return;}
        if(route.equals("auth/login") && method.equals("POST")) {respond(exchange,200,store.login(body(exchange,false)));return;}
        if(route.equals("auth/me") && method.equals("GET")) {respond(exchange,200,actor(exchange));return;}
        if(route.equals("auth/logout") && method.equals("POST")) {actor(exchange);store.logout(token(exchange));respond(exchange,200,message("Signed out"));return;}
        if(route.equals("catalog") && method.equals("GET")) {respond(exchange,200,store.catalog());return;}
        if(route.equals("products/mine") && method.equals("GET")) {respond(exchange,200,store.mine(actor(exchange)));return;}
        if(route.equals("products") && method.equals("POST")) {JsonObject actor=actor(exchange);respond(exchange,201,store.saveProduct(actor,null,body(exchange,false),true));return;}
        if(parts.length==2 && parts[0].equals("products")) {
            if(method.equals("GET")) {respond(exchange,200,store.product(parts[1],optionalActor(exchange)));return;}
            if(method.equals("PUT")) {JsonObject actor=actor(exchange);respond(exchange,200,store.saveProduct(actor,parts[1],body(exchange,false),false));return;}
            if(method.equals("DELETE")) {store.deleteProduct(actor(exchange),parts[1]);respond(exchange,200,message("Listing deleted"));return;}
        }
        if(route.equals("images") && method.equals("POST")) {JsonObject actor=actor(exchange);respond(exchange,201,store.upload(actor,body(exchange,true)));return;}
        if(parts.length==2 && parts[0].equals("images") && method.equals("GET")) {
            MarketplaceStore.Image image=store.image(parts[1]);
            exchange.getResponseHeaders().set("Content-Type",image.mimeType());
            exchange.getResponseHeaders().set("X-Content-Type-Options","nosniff");
            exchange.getResponseHeaders().set("Cache-Control","public, max-age=86400");
            exchange.sendResponseHeaders(200,image.bytes().length);
            try(var output=exchange.getResponseBody()) {output.write(image.bytes());}
            return;
        }
        if(route.equals("orders")) {
            if(method.equals("GET")) {respond(exchange,200,store.orders(actor(exchange)));return;}
            if(method.equals("POST")) {JsonObject actor=actor(exchange);respond(exchange,201,store.placeOrder(actor,body(exchange,false),exchange.getRequestHeaders().getFirst("Idempotency-Key")));return;}
        }
        if(parts.length==3 && parts[0].equals("order-items") && parts[2].equals("status") && method.equals("PUT")) {
            JsonObject actor=actor(exchange);respond(exchange,200,store.updateStatus(actor,parts[1],body(exchange,false)));return;
        }
        if(route.equals("reviews")) {
            if(method.equals("GET")) {respond(exchange,200,store.reviews(query(exchange).getOrDefault("productId","")));return;}
            if(method.equals("POST")) {JsonObject actor=actor(exchange);respond(exchange,201,store.review(actor,body(exchange,false)));return;}
        }
        if(route.equals("admin/overview") && method.equals("GET")) {respond(exchange,200,store.overview(actor(exchange)));return;}
        if(parts.length==4 && parts[0].equals("admin") && parts[1].equals("sellers") && parts[3].equals("verification") && method.equals("PUT")) {
            JsonObject actor=actor(exchange);respond(exchange,200,store.verifySeller(actor,parts[2],body(exchange,false)));return;
        }
        if(route.equals("admin/categories") && method.equals("POST")) {JsonObject actor=actor(exchange);respond(exchange,201,store.category(actor,body(exchange,false)));return;}
        if(parts.length==3 && parts[0].equals("admin") && parts[1].equals("categories") && method.equals("DELETE")) {store.deleteCategory(actor(exchange),parts[2]);respond(exchange,200,message("Category deleted"));return;}
        if(parts.length==2 && parts[0].equals("vendors") && method.equals("GET")) {respond(exchange,200,store.vendor(parts[1]));return;}
        throw new ApiException(404,"Route not found");
    }

    private JsonObject actor(HttpExchange exchange) throws SQLException {return store.authenticate(token(exchange));}
    private JsonObject optionalActor(HttpExchange exchange) throws SQLException {
        return exchange.getRequestHeaders().containsKey("Authorization")?actor(exchange):null;
    }
    private String token(HttpExchange exchange) {
        String authorization=exchange.getRequestHeaders().getFirst("Authorization");
        if(authorization==null || !authorization.startsWith("Bearer ")) throw new ApiException(401,"Sign in to continue");
        return authorization.substring(7);
    }
    private JsonObject body(HttpExchange exchange,boolean image) throws IOException {
        int limit=image?2_800_000:256*1024;
        String type=exchange.getRequestHeaders().getFirst("Content-Type");
        if(type!=null && !type.toLowerCase(java.util.Locale.ROOT).startsWith("application/json")) throw new ApiException(415,"Use application/json");
        byte[] bytes=exchange.getRequestBody().readNBytes(limit+1);
        if(bytes.length>limit) throw new ApiException(413,image?"Image must be at most 2 MiB":"Request body is too large");
        try {
            JsonElement parsed=JSON.fromJson(new String(bytes,StandardCharsets.UTF_8),JsonElement.class);
            if(parsed==null || !parsed.isJsonObject()) throw new ApiException(400,"Request body must be a JSON object");
            return parsed.getAsJsonObject();
        } catch(JsonParseException invalid) {throw new ApiException(400,"Request body must be valid JSON");}
    }
    private Map<String,String> query(HttpExchange exchange) {
        Map<String,String> values=new HashMap<>(); String raw=exchange.getRequestURI().getRawQuery();
        if(raw!=null) for(String pair:raw.split("&")) {
            String[] split=pair.split("=",2);
            try {values.put(URLDecoder.decode(split[0],StandardCharsets.UTF_8),split.length>1?URLDecoder.decode(split[1],StandardCharsets.UTF_8):"");}
            catch(IllegalArgumentException invalid) {throw new ApiException(400,"Invalid query");}
        }
        return values;
    }
    private static JsonObject message(String text) {JsonObject value=new JsonObject();value.addProperty("message",text);return value;}
    private void respond(HttpExchange exchange,int status,JsonElement value) throws IOException {
        byte[] bytes=value.toString().getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type","application/json; charset=utf-8");
        exchange.getResponseHeaders().set("Cache-Control","no-store");
        exchange.getResponseHeaders().set("X-Content-Type-Options","nosniff");
        exchange.sendResponseHeaders(status,bytes.length);
        try(var output=exchange.getResponseBody()) {output.write(bytes);}
    }
    @Override public void close() {
        if(!closed.compareAndSet(false,true)) return;
        server.stop(0); workers.shutdownNow();
        try {store.close();} catch(SQLException error) {throw new IllegalStateException(error);}
    }
}
