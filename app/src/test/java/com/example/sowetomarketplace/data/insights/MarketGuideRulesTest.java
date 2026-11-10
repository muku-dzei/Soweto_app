package com.example.sowetomarketplace.data.insights;

import org.junit.Test;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import static org.junit.Assert.*;

public class MarketGuideRulesTest {
    @Test public void explicitTotalBudgetAlsoAppliesToPerUnitQuery() {
        MarketInsightsEngine.Request parsed = new MarketInsightsEngine.Request(Collections.singletonList("rice"), "Groceries", "kg", new BigDecimal("10"), 1500L, true, "ZMW");
        MarketInsightsEngine.Request filtered = MarketGuideRules.withTotalBudget(parsed, "100.00");
        MarketInsightsEngine.Comparison result = MarketInsightsEngine.compare(Arrays.asList(listing("a", 900), listing("b", 1100)), filtered, 1000L);
        assertEquals(1, result.offers.size());
        assertEquals("a", result.offers.get(0).listing.id);
        assertEquals(9000L, result.offers.get(0).totalMinor);
        assertEquals("kg", filtered.unit);
        assertEquals("Groceries", filtered.category);
    }
    @Test public void blankBudgetDoesNotAddAFilter() {
        MarketInsightsEngine.Request request = new MarketInsightsEngine.Request(Collections.emptyList(), "", null, null, null, false, "ZMW");
        assertSame(request, MarketGuideRules.withTotalBudget(request, " "));
    }
    @Test public void invalidBudgetIsRejectedInsteadOfBecomingZeroOrRounded() {
        MarketInsightsEngine.Request request = new MarketInsightsEngine.Request(Collections.emptyList(), "", null, null, null, false, "ZMW");
        for (String value : Arrays.asList("0", "-1", "abc", "1.234", "1e3", "99999999999999999999999999999999")) {
            try { MarketGuideRules.withTotalBudget(request, value); fail("Accepted " + value); }
            catch (IllegalArgumentException expected) { assertTrue(expected.getMessage().contains("budget")); }
        }
    }
    @Test public void faqAnswersComeFromExplicitAppBehaviours() {
        assertTrue(MarketGuideRules.helpAnswer("How do I pay?").contains("simulated"));
        assertTrue(MarketGuideRules.helpAnswer("How do I collect my order?").contains("Ready"));
        assertTrue(MarketGuideRules.helpAnswer("privacy").contains("configured server"));
        assertTrue(MarketGuideRules.helpAnswer("admin help").contains("administrator"));
        assertTrue(MarketGuideRules.helpAnswer("contact support").contains("contact address"));
        assertTrue(MarketGuideRules.helpAnswer("in Bemba please").contains("English"));
        assertNull(MarketGuideRules.helpAnswer("wooden bowl"));
    }
    @Test public void budgetAlternativesUseStockFulfilmentAndActualSeller() {
        String raw = "two bags or baskets under ZMW 400, pickup only";
        assertFalse(MarketGuideRules.productQuery(raw).contains("pickup"));
        MarketInsightsEngine.Request request = new MarketInsightsEngine.Request(
                java.util.Arrays.asList("bags", "or", "baskets"), "", "piece", new BigDecimal("2"),
                40000L, false, "ZMW");
        request = MarketGuideRules.withFulfilment(request, raw);
        assertEquals(MarketInsightsEngine.Fulfilment.PICKUP, request.fulfilment);
        java.util.List<MarketInsightsEngine.Listing> listings = java.util.Arrays.asList(
                offer("a", "Chitenge Tote Bag", "Lusaka Studio", 18000, 3, true),
                offer("b", "Woven Grass Basket", "Southern Weavers", 21000, 2, true),
                offer("c", "Small Bag", "Other Seller", 10000, 1, true),
                offer("d", "Canvas Bag", "Delivery Seller", 11000, 3, false),
                offer("e", "Coffee", "Other Seller", 9000, 3, true));
        MarketInsightsEngine.Comparison matches = MarketInsightsEngine.compare(listings, request, 1000L);
        assertEquals(1, matches.offers.size());
        assertEquals("Lusaka Studio", matches.offers.get(0).listing.sellerName);
        assertEquals(36000L, matches.offers.get(0).totalMinor);
        assertEquals("b", matches.closestOverBudget.listing.id);

        MarketInsightsEngine.Request seller = new MarketInsightsEngine.Request(
                java.util.Arrays.asList("Southern", "Weavers"), "", null, null, 22000L, false, "ZMW");
        MarketInsightsEngine.Comparison bySeller = MarketInsightsEngine.compare(listings, seller, 1000L);
        assertEquals(1, bySeller.offers.size());
        assertEquals("b", bySeller.offers.get(0).listing.id);

        MarketInsightsEngine.Request lower = MarketGuideRules.withTotalBudget(request, "350");
        MarketInsightsEngine.Comparison over = MarketInsightsEngine.compare(listings, lower, 1000L);
        assertTrue(over.offers.isEmpty());
        assertEquals("a", over.closestOverBudget.listing.id);
    }

    private MarketInsightsEngine.Listing offer(String id, String title, String seller, long price, int stock, boolean pickup) {
        return new MarketInsightsEngine.Listing(id, title, "Market", seller, id, "piece", "ZMW",
                price, stock, "LIVE", false, 1000L, "", pickup, true);
    }

    private MarketInsightsEngine.Listing listing(String id, long price) {
        return new MarketInsightsEngine.Listing(id, "Rice", "Groceries", "Seller", "vendor", "kg", "ZMW", price, 30, "LIVE", false, 1000L);
    }
}
