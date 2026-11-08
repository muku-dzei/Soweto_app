package com.example.sowetomarketplace.data.remote;

import com.google.gson.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

/** Small synchronous transport; callers run it on the repository executor. */
public final class RemoteApi {
    public static final Gson GSON = new Gson();
    private final String base;
    private final String token;
    public static final class Failure extends RuntimeException {
        public final int status;
        public Failure(int status, String message) { super(message);this.status=status; }
    }
    public RemoteApi() { this(RemoteConfig.baseUrl(),RemoteConfig.token()); }
    public RemoteApi(String base,String token){this.base=base;this.token=token==null?"":token;}
    public JsonElement request(String method,String path,JsonElement body) {
        if(base.isEmpty())throw new Failure(0,"Choose a shared market server first");
        HttpURLConnection connection=null;
        try {
            connection=(HttpURLConnection)new URL(base+"/api/v1"+path).openConnection();
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(7000);connection.setReadTimeout(12000);connection.setRequestMethod(method);
            connection.setRequestProperty("Accept","application/json");
            if(!token.isEmpty())connection.setRequestProperty("Authorization","Bearer "+token);
            if(body!=null){connection.setDoOutput(true);connection.setRequestProperty("Content-Type","application/json; charset=utf-8");
                byte[] bytes=GSON.toJson(body).getBytes(StandardCharsets.UTF_8);connection.setFixedLengthStreamingMode(bytes.length);
                try(OutputStream stream=connection.getOutputStream()){stream.write(bytes);}}
            int status=connection.getResponseCode();
            InputStream input=status>=400?connection.getErrorStream():connection.getInputStream();
            String response=input==null?"":read(input,8*1024*1024);
            JsonElement json=response.isEmpty()?new JsonObject():JsonParser.parseString(response);
            if(status<200||status>=300){String message="Shared market request failed ("+status+")";
                if(json.isJsonObject()&&json.getAsJsonObject().has("message"))message=json.getAsJsonObject().get("message").getAsString();
                throw new Failure(status,message);}
            return json;
        }catch(Failure failure){throw failure;}
        catch(IOException|JsonParseException failure){throw new Failure(0,"Cannot reach the shared market. Check the server address and connection; no local transaction was substituted.");}
        finally{if(connection!=null)connection.disconnect();}
    }
    public static String segment(String value){try{return URLEncoder.encode(value,StandardCharsets.UTF_8.name()).replace("+","%20");}catch(UnsupportedEncodingException impossible){throw new AssertionError(impossible);}}
    private static String read(InputStream input,int maximum)throws IOException{
        try(InputStream stream=input;ByteArrayOutputStream bytes=new ByteArrayOutputStream()){
            byte[] buffer=new byte[8192];int count;while((count=stream.read(buffer))!=-1){if(bytes.size()+count>maximum)throw new IOException("Response too large");bytes.write(buffer,0,count);}return bytes.toString(StandardCharsets.UTF_8.name());}
    }
}
