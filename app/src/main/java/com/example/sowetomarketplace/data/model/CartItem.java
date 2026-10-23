package com.example.sowetomarketplace.data.model;

import java.util.Locale;

public class CartItem {
    public final Product product;
    public int quantity;

    public CartItem(Product product, int quantity) {
        this.product = product;
        this.quantity = Math.max(1, quantity);
    }

    public double getTotalPrice() {
        return product.price * quantity;
    }

    public String getFormattedTotalPrice() {
        String curr = (product.currency != null && !product.currency.trim().isEmpty()) ? product.currency.trim() + " " : "";
        return curr + String.format(Locale.getDefault(), "%,.2f", getTotalPrice());
    }
}
