package com.example.sowetomarketplace.data.repo;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.sowetomarketplace.data.model.CartItem;
import com.example.sowetomarketplace.data.model.Product;

import java.util.ArrayList;
import java.util.List;

public class CartRepository {

    private static CartRepository INSTANCE;

    private final MutableLiveData<List<CartItem>> cartLiveData = new MutableLiveData<>(new ArrayList<>());
    private final List<CartItem> itemList = new ArrayList<>();

    public static synchronized CartRepository get() {
        if (INSTANCE == null) {
            INSTANCE = new CartRepository();
        }
        return INSTANCE;
    }

    private CartRepository() {}

    public LiveData<List<CartItem>> getCartItems() {
        return cartLiveData;
    }

    public synchronized void addToCart(Product product) {
        if (product == null) return;

        CartItem existing = null;
        for (CartItem item : itemList) {
            if (item.product.id.equalsIgnoreCase(product.id)) {
                existing = item;
                break;
            }
        }

        if (existing != null) {
            existing.quantity++;
        } else {
            itemList.add(new CartItem(product, 1));
        }

        notifyChanges();
    }

    public synchronized void removeFromCart(CartItem item) {
        if (item == null) return;
        itemList.removeIf(existing -> existing.product.id.equalsIgnoreCase(item.product.id));
        notifyChanges();
    }

    public synchronized void updateQuantity(CartItem item, int delta) {
        if (item == null) return;
        CartItem stored = null;
        for (CartItem existing : itemList) {
            if (existing.product.id.equalsIgnoreCase(item.product.id)) {
                stored = existing;
                break;
            }
        }
        if (stored == null) return;
        stored.quantity += delta;
        if (stored.quantity <= 0) {
            itemList.remove(stored);
        }
        notifyChanges();
    }

    public synchronized void clearCart() {
        itemList.clear();
        notifyChanges();
    }

    public synchronized double getSubtotal() {
        double subtotal = 0;
        for (CartItem item : itemList) {
            subtotal += item.getTotalPrice();
        }
        return subtotal;
    }

    public synchronized double getDeliveryFee() {
        return itemList.isEmpty() ? 0.0 : 25.0; // 25 ZMW local delivery
    }

    public synchronized double getTotalAmount() {
        return getSubtotal() + getDeliveryFee();
    }

    public synchronized int getTotalItemCount() {
        int total = 0;
        for (CartItem item : itemList) {
            total += item.quantity;
        }
        return total;
    }

    private void notifyChanges() {
        List<CartItem> snapshot = new ArrayList<>();
        for (CartItem item : itemList) {
            snapshot.add(new CartItem(item.product, item.quantity));
        }
        cartLiveData.setValue(snapshot);
    }
}
