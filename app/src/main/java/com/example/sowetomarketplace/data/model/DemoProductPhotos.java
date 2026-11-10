package com.example.sowetomarketplace.data.model;

import com.example.sowetomarketplace.R;

/** Packaged photos for two built-in examples, including existing demo databases. */
public final class DemoProductPhotos {
    private DemoProductPhotos() {}

    public static String resolve(String id, String sellerAccountId, String imageUrl) {
        if (sellerAccountId != null) return imageUrl;
        if ("p2".equals(id)) return resource(R.drawable.market_demo_chitenge_tote);
        if ("p4".equals(id)) return resource(R.drawable.market_demo_woven_basket);
        return imageUrl;
    }

    private static String resource(int drawableId) {
        return "android.resource://com.example.sowetomarketplace/" + drawableId;
    }
}
