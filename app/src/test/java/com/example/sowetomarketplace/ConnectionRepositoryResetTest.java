package com.example.sowetomarketplace;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.content.Context;
import android.os.Looper;
import com.example.sowetomarketplace.data.local.AddressEntity;
import com.example.sowetomarketplace.data.local.AppDatabase;
import com.example.sowetomarketplace.data.local.DemoOrderEntity;
import com.example.sowetomarketplace.data.model.UserSession;
import com.example.sowetomarketplace.data.remote.RemoteConfig;
import com.example.sowetomarketplace.data.remote.RemoteSync;
import com.example.sowetomarketplace.data.repo.CustomerRepository;
import com.example.sowetomarketplace.data.repo.DemoOrderRepository;
import com.example.sowetomarketplace.ui.settings.ConnectionSettingsActivity;
import java.lang.reflect.Field;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

/** Connection switching must rebind every repository to the selected market's database. */
@RunWith(RobolectricTestRunner.class) @Config(sdk = 34)
public class ConnectionRepositoryResetTest {
    private Context context;
    private String previousDatabase;
    private ActivityController<ConnectionSettingsActivity> controller;

    @Before public void prepareConnectedCache() throws Exception {
        context = RuntimeEnvironment.getApplication();
        drainWrites();
        UserSession.get().logout();
        AppDatabase.resetForTests();
        clearRepositorySingletons();
        RemoteSync.initialize(context);
        RemoteConfig.select("http://127.0.0.1:18765", true);
        previousDatabase = RemoteConfig.databaseName();
        context.deleteDatabase(previousDatabase);
        context.deleteDatabase("soweto_market_database");
        CustomerRepository.get(context).saveAddress("old-buyer", "Old market", "Old market address");
        DemoOrderRepository.get(context).placeDemoOrder(order("old-order", "old-buyer"));
        drainWrites();
    }

    @After public void cleanup() throws Exception {
        drainWrites();
        if (controller != null) controller.pause().stop().destroy();
        UserSession.get().logout();
        AppDatabase.resetForTests();
        clearRepositorySingletons();
        RemoteConfig.select("", true);
        context.deleteDatabase("soweto_market_database");
        if (previousDatabase != null) context.deleteDatabase(previousDatabase);
    }

    @Test public void addressRepositoryWritesIntoSelectedMarketAfterSwitch() throws Exception {
        selectLocalMarketInSettings();
        CustomerRepository.get(context).saveAddress("new-buyer", "Home", "23 New Market Road");
        drainWrites();
        AddressEntity saved = AppDatabase.databaseWriteExecutor.submit(() ->
                AppDatabase.getDatabase(context).customerDao().addressSync("new-buyer")).get(5, TimeUnit.SECONDS);
        assertNotNull("Address writes after switching must reach the newly selected market", saved);
        assertEquals("23 New Market Road", saved.addressLine);
    }

    @Test public void demoOrderRepositoryWritesIntoSelectedMarketAfterSwitch() throws Exception {
        selectLocalMarketInSettings();
        DemoOrderRepository.get(context).placeDemoOrder(order("new-order", "new-buyer"));
        drainWrites();
        DemoOrderEntity saved = AppDatabase.databaseWriteExecutor.submit(() ->
                AppDatabase.getDatabase(context).orderDao().orderById("new-order")).get(5, TimeUnit.SECONDS);
        assertNotNull("Demo order writes after switching must reach the newly selected market", saved);
        assertEquals("new-buyer", saved.customerAccountId);
        assertEquals(1250, saved.totalMinor);
    }

    private void selectLocalMarketInSettings() throws Exception {
        controller = Robolectric.buildActivity(ConnectionSettingsActivity.class).setup();
        ConnectionSettingsActivity activity = controller.get();
        activity.findViewById(R.id.buttonLocalMarket).performClick();
        await(() -> !RemoteConfig.enabled() && activity.isFinishing());
        drainWrites();
        assertEquals("soweto_market_database", RemoteConfig.databaseName());
    }

    private static DemoOrderEntity order(String id, String buyer) {
        return new DemoOrderEntity(id, buyer, "PICKUP", "", "", "CASH_SIMULATED",
                1250, 0, 1250, 1, System.currentTimeMillis(), "PLACED");
    }

    private static void drainWrites() throws Exception {
        AppDatabase.databaseWriteExecutor.submit(() -> {}).get(10, TimeUnit.SECONDS);
        shadowOf(Looper.getMainLooper()).idle();
    }

    private static void await(BooleanSupplier ready) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (!ready.getAsBoolean() && System.nanoTime() < deadline) {
            shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(10);
        }
        assertTrue("Connection settings did not finish switching markets", ready.getAsBoolean());
    }

    /** Isolates fixtures without depending on reset hooks that this regression requires. */
    private static void clearRepositorySingletons() throws Exception {
        for (Class<?> type : new Class<?>[]{CustomerRepository.class, DemoOrderRepository.class}) {
            Field instance = type.getDeclaredField("INSTANCE");
            instance.setAccessible(true);
            instance.set(null, null);
        }
    }
}
