package com.example.sowetomarketplace.data.remote;

import android.content.Context;
import android.net.Uri;
import android.util.Base64;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import com.example.sowetomarketplace.data.local.*;
import com.example.sowetomarketplace.data.model.UserSession;
import com.example.sowetomarketplace.data.repo.RepositoryResult;
import com.google.gson.*;
import java.io.*;
import java.util.*;
import java.util.function.Consumer;

/** Shared-mode responses update only its separate Room cache. Never falls back to local writes. */
public final class RemoteSync {
    private static Context context;
    private static final MutableLiveData<String> status=new MutableLiveData<>("");
    private RemoteSync(){}
    public static void initialize(Context value){context=value.getApplicationContext();RemoteConfig.initialize(context);}
    public static LiveData<String> status(){return status;}
    public static void refresh(){refresh(null);}
    public static void refresh(Consumer<String> callback){
        if(!RemoteConfig.enabled()){if(callback!=null)callback.accept(null);return;}
        final OperationIdentity actor=OperationIdentity.capture();
        final String origin=actor.origin;final String session=actor.token;
        AppDatabase.databaseWriteExecutor.execute(()->{
            try{
                actor.requireCurrent();
                RemoteApi api=new RemoteApi(origin,session);AppDatabase db=AppDatabase.getDatabase(context);
                JsonObject catalog=api.request("GET","/catalog",null).getAsJsonObject();
                List<ProductEntity> products=list(catalog.get("products"),ProductEntity.class);
                List<CategoryEntity> categories=list(catalog.get("categories"),CategoryEntity.class);
                List<ReviewEntity> vendorReviews=new ArrayList<>();
                Set<String> reviewedProducts=new HashSet<>();
                if(!session.isEmpty()&&actor.authenticated&&actor.role==UserSession.UserRole.SELLER){
                    List<ProductEntity> owned=list(api.request("GET","/products/mine",null),ProductEntity.class);
                    products.addAll(owned);
                    // Include sold-out and draft listings, which the public catalog omits.
                    for(ProductEntity product:owned){
                        reviewedProducts.add(product.id);
                        vendorReviews.addAll(list(api.request("GET","/reviews?productId="+RemoteApi.segment(product.id),null),ReviewEntity.class));
                    }
                }
                actor.requireCurrent();
                db.runInTransaction(()->{db.productDao().clearAll();for(ProductEntity p:products){resolveImage(p);db.productDao().insert(p);}db.categoryDao().clearAll();for(CategoryEntity c:categories)db.categoryDao().upsert(c);for(ReviewEntity review:vendorReviews)db.reviewDao().upsert(review);});
                if(!session.isEmpty()&&actor.authenticated){
                    if (actor.role!=UserSession.UserRole.ADMIN) {
                        JsonObject orders=api.request("GET","/orders",null).getAsJsonObject();actor.requireCurrent();cacheOrders(db,orders);
                        if(actor.role==UserSession.UserRole.SELLER){
                            List<ReviewEntity> historicalReviews=new ArrayList<>();
                            // Deleted listings remain valid completed purchases and can receive reviews.
                            for(OrderItemEntity item:list(orders.get("items"),OrderItemEntity.class)){
                                if(actor.accountId.equals(item.vendorAccountId)&&item.productId!=null&&reviewedProducts.add(item.productId)){
                                    historicalReviews.addAll(list(api.request("GET","/reviews?productId="+RemoteApi.segment(item.productId),null),ReviewEntity.class));
                                }
                            }
                            actor.requireCurrent();
                            db.runInTransaction(()->{for(ReviewEntity review:historicalReviews)db.reviewDao().upsert(review);});
                        }
                    }
                    if(actor.role==UserSession.UserRole.ADMIN){JsonObject overview=api.request("GET","/admin/overview",null).getAsJsonObject();actor.requireCurrent();cacheAdmin(db,overview);}
                }
                status.postValue("Shared market is up to date");if(callback!=null)callback.accept(null);
            }catch(RuntimeException failure){status.postValue(failure.getMessage());if(callback!=null)callback.accept(failure.getMessage());}
        });
    }
    public static void cacheOrders(AppDatabase db,JsonObject result){
        List<DemoOrderEntity> orders=new ArrayList<>();
        if(result.has("orders"))orders=list(result.get("orders"),DemoOrderEntity.class);
        if(result.has("order"))orders.add(RemoteApi.GSON.fromJson(result.get("order"),DemoOrderEntity.class));
        final List<DemoOrderEntity> headers=orders;List<OrderItemEntity> items=list(result.get("items"),OrderItemEntity.class);
        db.runInTransaction(()->{for(DemoOrderEntity order:headers)db.orderDao().insert(order);db.orderDao().upsertItems(items);});
    }
    public static void cacheAdmin(AppDatabase db,JsonObject result){
        for(AccountEntity account:list(result.get("accounts"),AccountEntity.class)){account.passwordSalt="";account.passwordHash="";db.accountDao().upsert(account);}
        for(CategoryEntity category:list(result.get("categories"),CategoryEntity.class))db.categoryDao().upsert(category);
        for(ActivityEventEntity event:list(result.get("events"),ActivityEventEntity.class))db.activityEventDao().upsert(event);
        if(result.has("products"))for(ProductEntity product:list(result.get("products"),ProductEntity.class)){resolveImage(product);db.productDao().insert(product);}
    }
    public static void resolveImage(ProductEntity product){if(product.imageUrl!=null&&product.imageUrl.startsWith("/api/v1/images/"))product.imageUrl=RemoteConfig.baseUrl()+product.imageUrl;}
    public static AccountEntity account(JsonElement json){AccountEntity account=RemoteApi.GSON.fromJson(json,AccountEntity.class);account.passwordSalt="";account.passwordHash="";return account;}
    public static <T> List<T> list(JsonElement json,Class<T> type){List<T> output=new ArrayList<>();if(json!=null&&json.isJsonArray())for(JsonElement item:json.getAsJsonArray())output.add(RemoteApi.GSON.fromJson(item,type));return output;}
    public static void ensureCurrent(String origin,String token){if(!origin.equals(RemoteConfig.baseUrl())||!token.equals(RemoteConfig.token()))throw new RemoteApi.Failure(401,"The account or market changed; retry from the current account");}
    public static <T> RepositoryResult<T> failure(RuntimeException failure){
        RepositoryResult.Code code=failure instanceof RemoteApi.Failure&&((RemoteApi.Failure)failure).status==401?RepositoryResult.Code.INVALID_CREDENTIALS:RepositoryResult.Code.DATABASE_FAILURE;
        return RepositoryResult.failure(code,failure.getMessage()==null?"Shared market request failed":failure.getMessage());
    }
    public static String uploadImage(String value){
        return uploadImage(value,OperationIdentity.capture());
    }
    public static String uploadImage(String value,OperationIdentity actor){
        actor.requireCurrent();
        if(value!=null&&value.startsWith(actor.origin+"/api/v1/images/"))return value.substring(actor.origin.length());
        if(value==null||value.isEmpty()||value.startsWith("/api/v1/images/")||value.startsWith("https://")||value.startsWith("http://"))return value;
        try(InputStream stream=context.getContentResolver().openInputStream(Uri.parse(value));ByteArrayOutputStream output=new ByteArrayOutputStream()){
            if(stream==null)throw new IOException();byte[] buffer=new byte[8192];int read;
            while((read=stream.read(buffer))!=-1){if(output.size()+read>2*1024*1024)throw new IllegalArgumentException("Choose a photo smaller than 2 MB for the shared market");output.write(buffer,0,read);}
            byte[] bytes=output.toByteArray();String mime=imageMime(bytes);
            JsonObject body=new JsonObject();body.addProperty("base64",Base64.encodeToString(bytes,Base64.NO_WRAP));body.addProperty("mimeType",mime);
            actor.requireCurrent();
            String path=actor.api().request("POST","/images",body).getAsJsonObject().get("imageUrl").getAsString();
            actor.requireCurrent();
            return path;
        }catch(IOException failure){throw new IllegalArgumentException("Unable to read the listing photo");}
    }
    private static String imageMime(byte[] bytes){
        if(bytes.length>=8&&Arrays.equals(Arrays.copyOf(bytes,8),new byte[]{(byte)137,80,78,71,13,10,26,10}))return "image/png";
        if(bytes.length>=3&&bytes[0]==(byte)255&&bytes[1]==(byte)216&&bytes[2]==(byte)255)return "image/jpeg";
        if(bytes.length>=12&&bytes[0]=='R'&&bytes[1]=='I'&&bytes[2]=='F'&&bytes[3]=='F'&&bytes[8]=='W'&&bytes[9]=='E'&&bytes[10]=='B'&&bytes[11]=='P')return "image/webp";
        throw new IllegalArgumentException("Choose a PNG, JPEG or WebP photo for the shared market");
    }
}
