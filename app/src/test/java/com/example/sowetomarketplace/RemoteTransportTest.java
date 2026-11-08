package com.example.sowetomarketplace;
import static org.junit.Assert.*;
import com.example.sowetomarketplace.data.remote.*;
import java.io.*;
import java.util.concurrent.*;
import java.net.*;
import org.junit.Test;
public class RemoteTransportTest {
 @Test public void localHttpAllowanceDoesNotAcceptPublicDnsWithPrivateLookingPrefix(){
  assertThrows(IllegalArgumentException.class,()->RemoteConfig.normalize("http://10.attacker.example:8080",true));
  assertEquals("http://10.0.2.2:8080",RemoteConfig.normalize("http://10.0.2.2:8080/api/v1/",true));
  assertThrows(IllegalArgumentException.class,()->RemoteConfig.normalize("http://192.168.1.5:8080",false));
 }
 @Test public void authenticatedRequestsDoNotFollowRedirects()throws Exception{
  ServerSocket server=new ServerSocket(0,10,InetAddress.getByName("127.0.0.1"));
  ExecutorService worker=Executors.newSingleThreadExecutor();
  worker.submit(()->{while(!server.isClosed())try(Socket socket=server.accept()){
   BufferedReader reader=new BufferedReader(new InputStreamReader(socket.getInputStream(),java.nio.charset.StandardCharsets.UTF_8));
   String first=reader.readLine(),line;while((line=reader.readLine())!=null&&!line.isEmpty()){}
   String response=first!=null&&first.contains("/redirect")?"HTTP/1.1 302 Found\r\nLocation: /api/v1/ok\r\nContent-Length: 0\r\nConnection: close\r\n\r\n":"HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: 2\r\nConnection: close\r\n\r\n{}";
   socket.getOutputStream().write(response.getBytes(java.nio.charset.StandardCharsets.UTF_8));socket.getOutputStream().flush();
  }catch(IOException closed){if(!server.isClosed())throw new RuntimeException(closed);}});
  try{RemoteApi client=new RemoteApi("http://127.0.0.1:"+server.getLocalPort(),"private-session");RemoteApi.Failure failure=assertThrows(RemoteApi.Failure.class,()->client.request("GET","/redirect",null));assertEquals(302,failure.status);}finally{server.close();worker.shutdownNow();}

 }
}
