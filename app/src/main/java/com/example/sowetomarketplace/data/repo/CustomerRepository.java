package com.example.sowetomarketplace.data.repo;

import android.content.Context;

import androidx.lifecycle.LiveData;

import com.example.sowetomarketplace.data.local.AddressEntity;
import com.example.sowetomarketplace.data.local.AppDatabase;
import com.example.sowetomarketplace.data.local.CustomerDao;
import com.example.sowetomarketplace.data.local.FavoriteEntity;

import java.util.List;

public class CustomerRepository {
    private static CustomerRepository INSTANCE;
    private final CustomerDao dao;

    public static synchronized CustomerRepository get(Context context) {
        if (INSTANCE == null) INSTANCE = new CustomerRepository(context);
        return INSTANCE;
    }

    public static synchronized void resetForConnectionChange() { INSTANCE = null; }

    private CustomerRepository(Context context) {
        dao = AppDatabase.getDatabase(context.getApplicationContext()).customerDao();
    }

    public LiveData<List<FavoriteEntity>> favorites(String accountId) { return dao.favorites(accountId); }
    public LiveData<AddressEntity> address(String accountId) { return dao.address(accountId); }

    public void toggleFavorite(String accountId, String productId) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            FavoriteEntity existing = dao.favorite(accountId, productId);
            if (existing == null) dao.saveFavorite(new FavoriteEntity(accountId, productId, System.currentTimeMillis()));
            else dao.deleteFavorite(existing);
        });
    }

    public void saveAddress(String accountId, String label, String line) {
        AppDatabase.databaseWriteExecutor.execute(() -> dao.saveAddress(new AddressEntity(accountId, label, line)));
    }
}
