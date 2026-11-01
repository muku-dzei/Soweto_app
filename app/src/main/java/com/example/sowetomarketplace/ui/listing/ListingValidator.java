package com.example.sowetomarketplace.ui.listing;

public final class ListingValidator {
    public static final class Result {
        public final boolean valid;
        public final String message;
        public final double price;
        public final int stock;
        Result(boolean valid, String message, double price, int stock) {
            this.valid = valid; this.message = message; this.price = price; this.stock = stock;
        }
    }
    public Result validate(String title, String priceText, String stockText, boolean pickup, boolean delivery) {
        if (title == null || title.trim().isEmpty()) return new Result(false, "Product title is required", 0, 0);
        double price; int stock;
        try { price = Double.parseDouble(priceText); stock = Integer.parseInt(stockText); }
        catch (RuntimeException invalid) { return new Result(false, "Enter a valid price and stock quantity", 0, 0); }
        if (!Double.isFinite(price) || price <= 0) return new Result(false, "Price must be greater than zero", 0, 0);
        if (stock < 0) return new Result(false, "Stock cannot be negative", 0, 0);
        if (!pickup && !delivery) return new Result(false, "Choose pickup or local delivery", 0, 0);
        return new Result(true, null, price, stock);
    }
}
