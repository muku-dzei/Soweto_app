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
    private MarketInsightsEngine.Listing listing(String id, long price) {
        return new MarketInsightsEngine.Listing(id, "Rice", "Groceries", "Seller", "vendor", "kg", "ZMW", price, 30, "LIVE", false, 1000L);
    }
}
