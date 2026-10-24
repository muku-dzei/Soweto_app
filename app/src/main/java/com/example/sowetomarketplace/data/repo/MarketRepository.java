package com.example.sowetomarketplace.data.repo;

import android.content.Context;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;

import com.example.sowetomarketplace.data.local.AppDatabase;
import com.example.sowetomarketplace.data.local.ProductDao;
import com.example.sowetomarketplace.data.local.ProductEntity;
import com.example.sowetomarketplace.data.model.Product;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class MarketRepository {

    public static class SellerReview {
        public final String reviewerName;
        public final String comment;
        public final float rating;
        public final String date;

        public SellerReview(String reviewerName, String comment, float rating, String date) {
            this.reviewerName = reviewerName;
            this.comment = comment;
            this.rating = rating;
            this.date = date;
        }
    }

    private static MarketRepository INSTANCE;
    private static Context appContext;
    private final ProductDao productDao;

    public static void init(Context context) {
        if (context != null) {
            appContext = context.getApplicationContext();
        }
        if (INSTANCE == null && appContext != null) {
            INSTANCE = new MarketRepository(appContext);
        }
    }

    public static MarketRepository get() {
        if (INSTANCE == null) {
            if (appContext == null) {
                throw new IllegalStateException("MarketRepository must be initialized with Context using MarketRepository.init(context) before calling get().");
            }
            INSTANCE = new MarketRepository(appContext);
        }
        return INSTANCE;
    }

    private MarketRepository(Context context) {
        AppDatabase db = AppDatabase.getDatabase(context);
        productDao = db.productDao();
    }

    public LiveData<List<Product>> feed() {
        LiveData<List<ProductEntity>> entityLiveData = productDao.getAllProducts();
        return Transformations.map(entityLiveData, entities -> {
            List<Product> list = new ArrayList<>();
            if (entities != null) {
                for (ProductEntity entity : entities) {
                    list.add(entity.toDomain());
                }
            }
            return list;
        });
    }

    public LiveData<List<Product>> discover() {
        LiveData<List<ProductEntity>> entityLiveData = productDao.getAllProducts();
        return Transformations.map(entityLiveData, entities -> {
            List<Product> list = new ArrayList<>();
            if (entities != null) {
                for (ProductEntity entity : entities) {
                    list.add(entity.toDomain());
                }
            }
            // Duplicate to simulate discover feed variety
            list.addAll(list);
            return list;
        });
    }

    private List<Product> sampleDiscover() {
        return sampleFeed();
    }
}
