package com.example.sowetomarketplace.data.insights;

import org.junit.Test;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import static org.junit.Assert.*;

public class MarketInsightsEngineTest {
    private static final long DAY = 86400000L;
    private static final long NOW = 20 * DAY + 12 * 3600000L;
    private MarketInsightsEngine.Listing listing(String id, String title, String unit, long price, int stock, String status, boolean draft, long updated) {
        return new MarketInsightsEngine.Listing(id, title, "Groceries", "Seller " + id, "vendor", unit, "ZMW", price, stock, status, draft, updated);
    }
    private MarketInsightsEngine.Request request(String keyword, String unit, String qty, Long budget) {
        return new MarketInsightsEngine.Request(Collections.singletonList(keyword), "", unit, new BigDecimal(qty), budget, false, "ZMW");
    }
    @Test public void totalBudgetUsesRequestedQuantityAndExcludesWrongUnitUnavailableAndDrafts() {
        MarketInsightsEngine.Comparison result = MarketInsightsEngine.compare(Arrays.asList(
                listing("a", "Rice", "kg", 1500, 30, "LIVE", false, NOW),
                listing("b", "Rice", "kg", 900, 30, "LIVE", false, NOW),
                listing("c", "Rice", "bag", 400, 30, "LIVE", false, NOW),
                listing("d", "Rice", "kg", 400, 30, "PAUSED", false, NOW),
                listing("e", "Rice", "kg", 400, 30, "LIVE", true, NOW),
                listing("f", "Rice", "kg", 400, 0, "LIVE", false, NOW)), request("rice", "kg", "10", 10000L), NOW);
        assertEquals(1, result.offers.size());
        assertEquals("b", result.offers.get(0).listing.id);
        assertEquals(9000, result.offers.get(0).totalMinor);
    }
    @Test public void comparisonRangesUseOnlyFreshSameProductUnitAndCurrency() {
        MarketInsightsEngine.Comparison result = MarketInsightsEngine.compare(Arrays.asList(
                listing("a", "Rice", "kg", 1500, 30, "LIVE", false, NOW),
                listing("b", "Rice", "kg", 900, 30, "LIVE", false, NOW - DAY),
                listing("c", "Rice", "kg", 100, 30, "LIVE", false, NOW - 9 * DAY),
                listing("d", "Rice", "kg", 50, 30, "LIVE", false, 0),
                listing("e", "Brown rice", "kg", 2000, 30, "LIVE", false, NOW)), request("rice", "kg", "1", null), NOW);
        assertEquals(5, result.offers.size());
        assertEquals(2, result.groups.size());
        MarketInsightsEngine.PriceGroup rice = result.groups.get(0);
        assertEquals(2, rice.freshSampleCount);
        assertEquals(Long.valueOf(900), rice.minUnitPriceMinor);
        assertEquals(Long.valueOf(1500), rice.maxUnitPriceMinor);
        assertEquals(MarketInsightsEngine.Freshness.UNKNOWN, result.offers.get(0).freshness);
    }
    @Test public void forecastsRequireThreeDistinctCompletedDaysAndIgnorePendingOldAndFutureSales() {
        MarketInsightsEngine.Sale day1 = sale("rice", 2, 1000, NOW - 2 * DAY, "COMPLETED");
        MarketInsightsEngine.Sale day2 = sale("rice", 4, 1000, NOW - DAY, "COMPLETED");
        MarketInsightsEngine.Summary low = MarketInsightsEngine.summarize(Collections.emptyList(), Arrays.asList(day1, day2, sale("rice", 100, 1000, NOW, "READY")), NOW);
        assertFalse(low.hasProjection);
        assertEquals(6000, low.revenueMinor);
        MarketInsightsEngine.Summary full = MarketInsightsEngine.summarize(Collections.singletonList(listing("rice", "Rice", "kg", 1000, 12, "LIVE", false, NOW)),
                Arrays.asList(day1, day2, sale("rice", 6, 1000, NOW, "COMPLETED"), sale("rice", 99, 1000, NOW - 8 * DAY, "COMPLETED"), sale("rice", 99, 1000, NOW + DAY, "COMPLETED")), NOW);
        assertTrue(full.hasProjection);
        assertEquals(3, full.distinctSalesDays);
        assertEquals(3, full.observedDays);
        assertEquals(4.0, full.averageDailyUnits, .001);
        assertEquals(28.0, full.projectedNextSevenDays, .001);
        assertEquals(3.0, full.topProducts.get(0).stockCoverDays, .001);
        assertEquals(12000, full.revenueMinor);
        assertEquals(3, full.completedItemCount);
    }
    @Test public void stockProjectionRequiresThatProductsOwnHistory() {
        MarketInsightsEngine.Summary result = MarketInsightsEngine.summarize(Collections.singletonList(listing("once", "Sugar", "kg", 1000, 12, "LIVE", false, NOW)),
                Arrays.asList(sale("rice", 2, 1000, NOW - 2 * DAY, "COMPLETED"), sale("rice", 2, 1000, NOW - DAY, "COMPLETED"), sale("once", 2, 1000, NOW, "COMPLETED")), NOW);
        assertTrue(result.hasProjection);
        assertFalse(result.topProducts.stream().filter(p -> p.productId.equals("once")).findFirst().get().hasProjection);
    }
    private MarketInsightsEngine.Sale sale(String id, int quantity, long price, long time, String status) {
        return new MarketInsightsEngine.Sale(id, id, quantity, price, time, status);
    }
}
