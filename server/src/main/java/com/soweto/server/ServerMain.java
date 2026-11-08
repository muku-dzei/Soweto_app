package com.soweto.server;

import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.CountDownLatch;

public final class ServerMain {
    private ServerMain() {}
    public static void main(String[] args) throws Exception {
        Map<String,String> environment=System.getenv();
        String host=environment.getOrDefault("MARKET_HOST","127.0.0.1");
        int port=Integer.parseInt(environment.getOrDefault("MARKET_PORT","8080"));
        if(port<1 || port>65535) throw new IllegalArgumentException("MARKET_PORT must be between 1 and 65535");
        Path database=Path.of(environment.getOrDefault("MARKET_DB","data/marketplace.sqlite"));
        MarketplaceServer server=new MarketplaceServer(database,new InetSocketAddress(host,port),environment);
        Runtime.getRuntime().addShutdownHook(new Thread(server::close,"marketplace-shutdown"));
        server.start();
        System.out.println("Soweto Marketplace Java server listening on "+host+":"+server.getPort());
        System.out.println("SQLite database: "+database.toAbsolutePath());
        new CountDownLatch(1).await();
    }
}
