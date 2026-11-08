package com.example.sowetomarketplace.data.model;

/** Android validation mirrors the shared API limits; checkout still validates persisted records. */
public final class MarketLimits {
    public static final double MIN_PRICE_ZMW=0.01d, MAX_PRICE_ZMW=10_000_000d;
    public static final int MAX_STOCK=1_000_000, MAX_QUANTITY=10_000, MAX_ORDER_LINES=100;
    private MarketLimits(){}
    public static boolean validPrice(double price){return Double.isFinite(price)&&price>=MIN_PRICE_ZMW&&price<=MAX_PRICE_ZMW;}
}
