package com.example.sowetomarketplace.data.repo;

import com.example.sowetomarketplace.data.local.*;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

public class CheckoutRepository {
    public static final class Request {
        public final String customerAccountId, fulfillmentMethod, deliveryAddress, sellerNotes, paymentMethod;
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
        AppDatabase.databaseWriteExecutor.execute(() -> {
            try {
                final DemoOrderEntity[] output = new DemoOrderEntity[1];
                database.runInTransaction(() -> output[0] = transact(request));
                callback.accept(RepositoryResult.success(output[0]));
            } catch (CheckoutFailure failure) {
                callback.accept(RepositoryResult.failure(failure.code, failure.getMessage()));
            } catch (RuntimeException failure) {
                callback.accept(RepositoryResult.failure(RepositoryResult.Code.DATABASE_FAILURE, "Unable to place the local order"));
            }
        });
    }

    private DemoOrderEntity transact(Request request) {
        List<PersistedCartEntity> cart = database.cartDao().itemsSync(request.customerAccountId);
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
            long unitMinor = Math.round(product.price * 100d);
            subtotal += unitMinor * cartItem.quantity; count += cartItem.quantity;
            items.add(new OrderItemEntity(UUID.randomUUID().toString(), orderId, product.id, product.sellerAccountId, product.title, unitMinor, cartItem.quantity, "PLACED"));
            product.stockQuantity -= cartItem.quantity;
            product.listingStatus = product.stockQuantity <= 0 ? "PAUSED" : product.stockQuantity <= 2 ? "LOW_STOCK" : "LIVE";
            product.updatedAt = System.currentTimeMillis(); changedProducts.add(product);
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
}
