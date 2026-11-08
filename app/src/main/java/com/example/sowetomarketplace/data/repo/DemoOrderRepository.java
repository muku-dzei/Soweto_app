package com.example.sowetomarketplace.data.repo;

import android.content.Context;

import androidx.lifecycle.LiveData;

import com.example.sowetomarketplace.data.local.AppDatabase;
import com.example.sowetomarketplace.data.local.DemoOrderEntity;
import com.example.sowetomarketplace.data.local.OrderDao;

import java.util.List;

public class DemoOrderRepository {
    private static DemoOrderRepository INSTANCE;
    private final OrderDao dao;

    public static synchronized DemoOrderRepository get(Context context) {
        if (INSTANCE == null) INSTANCE = new DemoOrderRepository(context);
        return INSTANCE;
    }

    public static synchronized void resetForConnectionChange() { INSTANCE = null; }

    private DemoOrderRepository(Context context) {
        dao = AppDatabase.getDatabase(context.getApplicationContext()).orderDao();
    }

    public LiveData<List<DemoOrderEntity>> orders(String customerEmail) { return dao.orders(customerEmail); }

    public void placeDemoOrder(DemoOrderEntity order) {
        if (order == null) return;
        AppDatabase.databaseWriteExecutor.execute(() -> dao.insert(order));
    }
}
