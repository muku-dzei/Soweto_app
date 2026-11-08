package com.example.sowetomarketplace.data.remote;

import android.content.Context;
import android.content.SharedPreferences;
import java.net.URI;

/** Connection selection is explicit. Local demo and each server use separate Room databases. */
public final class RemoteConfig {
    private static SharedPreferences preferences;
    private RemoteConfig() {}
    public static synchronized void initialize(Context context) {
        preferences = context.getApplicationContext().getSharedPreferences("shared_market_connection", Context.MODE_PRIVATE);
    }
    public static synchronized boolean enabled() { return !baseUrl().isEmpty(); }
    public static synchronized String baseUrl() { return preferences == null ? "" : preferences.getString("base_url", ""); }
    public static synchronized String token() { return preferences == null ? "" : preferences.getString("session_token", ""); }
    public static synchronized void setToken(String token) { if (preferences != null) preferences.edit().putString("session_token", token == null ? "" : token).apply(); }
    public static synchronized void clearToken() { setToken(""); }
    public static String normalize(String value, boolean allowLocalHttp) {
        String input = value == null ? "" : value.trim();
        if (input.isEmpty()) return "";
        try {
            URI uri = new URI(input);
            String scheme = uri.getScheme(), host = uri.getHost();
            if (host == null || uri.getUserInfo() != null || uri.getQuery() != null || uri.getFragment() != null)
                throw new IllegalArgumentException("Enter a server address without credentials, query or fragment");
            boolean local = host.equals("localhost") || host.equals("127.0.0.1") || host.equals("10.0.2.2")
                    || (ipv4(host) && (host.startsWith("192.168.") || host.startsWith("10.") || private172(host)));
            if (!"https".equalsIgnoreCase(scheme) && !("http".equalsIgnoreCase(scheme) && allowLocalHttp && local))
                throw new IllegalArgumentException("Use HTTPS, or a local network HTTP address in the debug app");
            String path = uri.getPath();
            if (path != null && !path.isEmpty() && !path.equals("/") && !path.equals("/api/v1") && !path.equals("/api/v1/"))
                throw new IllegalArgumentException("Enter the server origin, for example http://10.0.2.2:8080");
            return new URI(scheme.toLowerCase(java.util.Locale.ROOT),null,host,uri.getPort(),null,null,null).toString();
        } catch (java.net.URISyntaxException invalid) { throw new IllegalArgumentException("Invalid server address"); }
    }
    private static boolean ipv4(String host) {
        String[] parts=host.split("\\."); if(parts.length!=4)return false;
        for(String part:parts)try{if(part.isEmpty()||!part.matches("[0-9]{1,3}")||Integer.parseInt(part)>255)return false;}catch(NumberFormatException invalid){return false;}
        return true;
    }
    private static boolean private172(String host) {
        if (!host.startsWith("172.")) return false;
        try {int second=Integer.parseInt(host.split("\\.")[1]);return second>=16&&second<=31;}catch(RuntimeException invalid){return false;}
    }
    public static synchronized void select(String value, boolean allowLocalHttp) {
        if (preferences == null) throw new IllegalStateException("Connection settings are not initialized");
        preferences.edit().putString("base_url",normalize(value,allowLocalHttp)).remove("session_token").commit();
    }
    public static String databaseName() {
        if (!enabled()) return "soweto_market_database";
        try { byte[] hash=java.security.MessageDigest.getInstance("SHA-256").digest(baseUrl().getBytes(java.nio.charset.StandardCharsets.UTF_8));StringBuilder name=new StringBuilder("soweto_shared_");for(byte b:hash)name.append(String.format(java.util.Locale.ROOT,"%02x",b));return name+".db"; }catch(java.security.NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
    }
}
