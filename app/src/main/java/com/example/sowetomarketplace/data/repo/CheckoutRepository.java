package com.example.sowetomarketplace.data.repo;

import com.example.sowetomarketplace.data.local.*;
import com.example.sowetomarketplace.data.remote.*;
import com.google.gson.*;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

public class CheckoutRepository {
    public static final class Request {
        public final String customerAccountId, fulfillmentMethod, deliveryAddress, sellerNotes, paymentMethod;
        public String requestId = UUID.randomUUID().toString();
        public Request(String customerAccountId, String fulfillmentMethod, String deliveryAddress, String sellerNotes, String paymentMethod) {
            this.customerAccountId=customerAccountId; this.fulfillmentMethod=fulfillmentMethod; this.deliveryAddress=deliveryAddress; this.sellerNotes=sellerNotes; this.paymentMethod=paymentMethod;
        }
    }
    private static final class CheckoutFailure extends RuntimeException {
        final RepositoryResult.Code code;
        CheckoutFailure(RepositoryResult.Code code, String message){super(message);this.code=code;}
    }
    private final AppDatabase database;
    public CheckoutRepository(AppDatabase database){this.database=database;}

    public void placeOrder(Request request, Consumer<RepositoryResult<DemoOrderEntity>> callback) {
        final OperationIdentity actor=OperationIdentity.capture();
        AppDatabase.databaseWriteExecutor.execute(() -> {
            try {
                actor.requireActor(request.customerAccountId,com.example.sowetomarketplace.data.model.UserSession.UserRole.CUSTOMER);
                if (actor.shared) { placeRemote(request, actor, callback); return; }
                final DemoOrderEntity[] output = new DemoOrderEntity[1];
                database.runInTransaction(() -> output[0] = transact(request));
                callback.accept(RepositoryResult.success(output[0]));
            } catch (CheckoutFailure failure) {
                callback.accept(RepositoryResult.failure(failure.code, failure.getMessage()));
            } catch (RuntimeException failure) {
                callback.accept(failure instanceof RemoteApi.Failure ? RemoteSync.failure(failure) : RepositoryResult.failure(RepositoryResult.Code.DATABASE_FAILURE, "Unable to place the local order"));
            }
        });
    }

    private DemoOrderEntity transact(Request request) {
        if (!("PICKUP".equals(request.fulfillmentMethod) || "DELIVERY".equals(request.fulfillmentMethod))) throw new CheckoutFailure(RepositoryResult.Code.VALIDATION, "Choose pickup or delivery");
        if ("DELIVERY".equals(request.fulfillmentMethod) && (request.deliveryAddress == null || request.deliveryAddress.trim().isEmpty())) throw new CheckoutFailure(RepositoryResult.Code.VALIDATION, "Enter a delivery address");
        List<PersistedCartEntity> cart = database.cartDao().itemsSync(request.customerAccountId);
        if (cart.size() > com.example.sowetomarketplace.data.model.MarketLimits.MAX_ORDER_LINES) throw new CheckoutFailure(RepositoryResult.Code.VALIDATION,"Choose at most 100 different products per order");
        if (cart.isEmpty()) throw new CheckoutFailure(RepositoryResult.Code.VALIDATION, "Your cart is empty");
        String orderId = UUID.randomUUID().toString();
        long subtotal = 0; int count = 0; List<OrderItemEntity> items = new ArrayList<>();
        List<ProductEntity> changedProducts = new ArrayList<>();
        for (PersistedCartEntity cartItem : cart) {
            ProductEntity product = database.productDao().byId(cartItem.productId);
            if (product == null || product.isDraft || "PAUSED".equals(product.listingStatus)) throw new CheckoutFailure(RepositoryResult.Code.UNAVAILABLE_ITEM, "A cart item is no longer available");
            if (cartItem.quantity <= 0 || product.stockQuantity < cartItem.quantity) throw new CheckoutFailure(RepositoryResult.Code.INSUFFICIENT_STOCK, product.title + " does not have enough stock");
            if ("PICKUP".equals(request.fulfillmentMethod) && !product.pickupEnabled || "DELIVERY".equals(request.fulfillmentMethod) && !product.deliveryEnabled)
                throw new CheckoutFailure(RepositoryResult.Code.VALIDATION, "Not every item supports the selected fulfilment method");
            if (!com.example.sowetomarketplace.data.model.MarketLimits.validPrice(product.price) || cartItem.quantity > com.example.sowetomarketplace.data.model.MarketLimits.MAX_QUANTITY) throw new CheckoutFailure(RepositoryResult.Code.VALIDATION,"A listing price or quantity is outside the market limits. Review your cart.");
            long unitMinor = Math.round(product.price * 100d);
            subtotal = Math.addExact(subtotal,Math.multiplyExact(unitMinor,cartItem.quantity)); count += cartItem.quantity;
            items.add(new OrderItemEntity(UUID.randomUUID().toString(), orderId, product.id, product.sellerAccountId, product.title, unitMinor, cartItem.quantity, "PLACED"));
            product.stockQuantity -= cartItem.quantity;
            product.listingStatus = product.stockQuantity <= 0 ? "PAUSED" : product.stockQuantity <= 2 ? "LOW_STOCK" : "LIVE";
            product.updatedAt = Math.max(System.currentTimeMillis(), product.updatedAt + 1); changedProducts.add(product);
        }
        long deliveryFee = "DELIVERY".equals(request.fulfillmentMethod) ? 2500 : 0;
        DemoOrderEntity order = new DemoOrderEntity(orderId, request.customerAccountId, request.fulfillmentMethod,
                request.deliveryAddress, request.sellerNotes, request.paymentMethod, subtotal, deliveryFee,
                subtotal + deliveryFee, count, System.currentTimeMillis(), "PLACED");
        database.orderDao().insert(order); database.orderDao().insertItems(items);
        for (ProductEntity product : changedProducts) database.productDao().insert(product);
        database.cartDao().clear(request.customerAccountId);
        return order;
    }
    private void placeRemote(Request request, OperationIdentity actor, Consumer<RepositoryResult<DemoOrderEntity>> callback) {
        try {
            List<PersistedCartEntity> cart=database.cartDao().itemsSync(request.customerAccountId);
            if(cart.isEmpty()){callback.accept(RepositoryResult.failure(RepositoryResult.Code.VALIDATION,"Your cart is empty"));return;}
            JsonObject payload=new JsonObject();JsonArray items=new JsonArray();
            for(PersistedCartEntity row:cart){JsonObject item=new JsonObject();item.addProperty("productId",row.productId);item.addProperty("quantity",row.quantity);items.add(item);}
            payload.add("items",items);payload.addProperty("fulfillmentMethod",request.fulfillmentMethod);
            payload.addProperty("deliveryAddress",request.deliveryAddress);payload.addProperty("sellerNotes",request.sellerNotes);
            payload.addProperty("paymentMethod",request.paymentMethod);payload.addProperty("requestId",request.requestId);
            JsonObject response=actor.api().request("POST","/orders",payload).getAsJsonObject();
            actor.requireCurrent();RemoteSync.cacheOrders(database,response);
            DemoOrderEntity order=RemoteApi.GSON.fromJson(response.get("order"),DemoOrderEntity.class);
            database.cartDao().clear(request.customerAccountId);RemoteSync.refresh();callback.accept(RepositoryResult.success(order));
        } catch(RuntimeException failure){callback.accept(RemoteSync.failure(failure));}
    }

}
