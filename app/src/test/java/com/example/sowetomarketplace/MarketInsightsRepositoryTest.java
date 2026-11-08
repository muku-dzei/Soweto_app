package com.example.sowetomarketplace;

import androidx.room.Room;
import com.example.sowetomarketplace.data.insights.MarketInsightsEngine;
import com.example.sowetomarketplace.data.insights.MarketInsightsRepository;
import com.example.sowetomarketplace.data.local.AppDatabase;
import com.example.sowetomarketplace.data.local.DemoOrderEntity;
import com.example.sowetomarketplace.data.local.OrderItemEntity;
import com.example.sowetomarketplace.data.local.ProductEntity;
import com.example.sowetomarketplace.data.model.UserSession;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import java.util.Arrays;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class) @Config(sdk = 34)
public class MarketInsightsRepositoryTest {
    private AppDatabase database;
    private static final long NOW = 20 * MarketInsightsEngine.DAY_MS;
    @Before public void open() { database = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase.class).allowMainThreadQueries().build(); }
    @After public void close() { database.close(); }
    @Test public void publicLiveSummaryRejectsAnotherVendorAndUnauthenticatedReaders() {
        UserSession.get().loginAsSeller("Own store", "our@example.test", "Own store");
        String accountId = UserSession.get().getAccountId();
        MarketInsightsRepository repository = new MarketInsightsRepository(database, Runnable::run);
        MarketInsightsEngine.Summary other = repository.vendorSummary("another-vendor").getValue();
        assertNotNull(other);
        assertEquals(0, other.completedItemCount);
        UserSession.get().logout();
        MarketInsightsEngine.Summary loggedOut = repository.vendorSummary(accountId).getValue();
        assertNotNull(loggedOut);
        assertEquals(0, loggedOut.completedItemCount);
    }
    @Test public void summaryReadsActualCompletedItemsAndScopesSeller() {
        database.orderDao().insert(new DemoOrderEntity("order", "customer", "PICKUP", null, null, "SIMULATED", 9000, 0, 9000, 4, NOW, "PLACED"));
        database.orderDao().insertItems(Arrays.asList(
                new OrderItemEntity("our-complete", "order", "rice", "our-vendor", "Rice", 1500, 2, "COMPLETED"),
                new OrderItemEntity("our-pending", "order", "rice", "our-vendor", "Rice", 1500, 2, "READY"),
                new OrderItemEntity("other", "order", "rice", "other-vendor", "Rice", 1500, 2, "COMPLETED")));
        MarketInsightsEngine.Summary summary = new MarketInsightsRepository(database, Runnable::run).vendorSummarySync("our-vendor", NOW);
        assertEquals(3000, summary.revenueMinor);
        assertEquals(2, summary.units);
        assertEquals(1, summary.completedItemCount);
        assertFalse(summary.hasProjection);
    }
    @Test public void projectionStockCoverUsesOnlyOwnedCurrentListing() {
        ProductEntity product = new ProductEntity(); product.id = "rice"; product.title = "Rice"; product.price = 15; product.priceUnit = "kg";
        product.currency = "ZMW"; product.sellerAccountId = "our-vendor"; product.stockQuantity = 12; database.productDao().insert(product);
        for (int day = 0; day < 3; day++) {
            String id = "order-" + day;
            database.orderDao().insert(new DemoOrderEntity(id, "customer", "PICKUP", null, null, "SIMULATED", 3000, 0, 3000, 1, NOW - day * MarketInsightsEngine.DAY_MS, "COMPLETED"));
            database.orderDao().insertItems(Arrays.asList(new OrderItemEntity("item-" + day, id, "rice", "our-vendor", "Rice", 1500, 2, "COMPLETED")));
        }
        MarketInsightsEngine.Summary summary = new MarketInsightsRepository(database, Runnable::run).vendorSummarySync("our-vendor", NOW);
        assertTrue(summary.hasProjection);
        assertEquals(6.0, summary.topProducts.get(0).stockCoverDays, .001);
        assertEquals(14.0, summary.topProducts.get(0).projectedNextSevenDays, .001);
    }
}
