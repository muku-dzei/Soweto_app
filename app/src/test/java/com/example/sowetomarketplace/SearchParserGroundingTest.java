package com.example.sowetomarketplace;

import com.example.sowetomarketplace.data.ai.MarketConnectAiService;
import org.junit.Test;
import java.math.BigDecimal;
import static org.junit.Assert.*;

public class SearchParserGroundingTest {
    private MarketConnectAiService.SearchQuery parse(String text) {
        return ((MarketConnectAiService.AIResult.Success<MarketConnectAiService.SearchQuery>) new MarketConnectAiService.LocalSearchParser().parse(text)).data();
    }
    @Test public void parsesAttachedQuantityWithoutMakingItAKeyword() {
        MarketConnectAiService.SearchQuery query = parse("10kg rice under K100");
        assertEquals(new BigDecimal("10"), query.quantity);
        assertEquals(MarketConnectAiService.Unit.KG, query.unit);
        assertEquals("rice", query.keywordText());
        assertEquals(new BigDecimal("100"), query.maxPrice);
        assertEquals(MarketConnectAiService.PriceBasis.TOTAL, query.priceBasis);
    }
    @Test public void distinguishesPerUnitBudgetAndPluralUnits() {
        MarketConnectAiService.SearchQuery query = parse("2 pieces wooden bowl under K80 per piece");
        assertEquals(new BigDecimal("2"), query.quantity);
        assertEquals(MarketConnectAiService.Unit.PIECE, query.unit);
        assertEquals(MarketConnectAiService.PriceBasis.PER_UNIT, query.priceBasis);
        assertEquals("wooden bowl", query.keywordText());
    }
    @Test public void quantityWithoutUnitAsksForClarification() {
        assertTrue(parse("10 rice under 100").needsClarification());
    }
    @Test public void explicitUnsupportedLanguageKeepsEnglishFallbackClear() {
        MarketConnectAiService.SearchQuery query = parse("in Bemba 10kg rice");
        assertTrue(query.clarifications.stream().anyMatch(c -> c.question.contains("English")));
    }
    @Test public void budgetOnlySearchHasNoProductKeywords() {
        for (String text : new String[] {"350", "ZMW 350", "K350", "my budget is 350 kwacha"}) {
            MarketConnectAiService.SearchQuery query = parse(text);
            assertFalse(text, query.needsClarification());
            assertTrue(text, query.keywords.isEmpty());
            assertEquals(text, new BigDecimal("350"), query.maxPrice);
        }
    }

    @Test public void countedBagsAreProductsWhenNoPackageContentsFollow() {
        MarketConnectAiService.SearchQuery query = parse("I need two bags for under ZMW 400 total");
        assertFalse(query.needsClarification());
        assertEquals(new BigDecimal("2"), query.quantity);
        assertEquals(MarketConnectAiService.Unit.PIECE, query.unit);
        assertEquals("bags", query.keywordText());
        assertEquals(new BigDecimal("400"), query.maxPrice);
        MarketConnectAiService.SearchQuery packaged = parse("two bags of rice under K200");
        assertEquals(MarketConnectAiService.Unit.BAG, packaged.unit);
        assertEquals("rice", packaged.keywordText());
    }

    @Test public void shoppingPhrasesKeepAlternativesAndSellerNames() {
        assertEquals("baskets or bags", parse("Show me baskets or bags under ZMW 350").keywordText());
        MarketConnectAiService.SearchQuery counted = parse("two bags or baskets under ZMW 400");
        assertEquals("bags or baskets", counted.keywordText());
        assertEquals(new BigDecimal("2"), counted.quantity);
        MarketConnectAiService.SearchQuery query = parse("What can I buy from Southern Weavers with K1,250?");
        assertFalse(query.needsClarification());
        assertEquals("Southern Weavers", query.keywordText());
        assertEquals(new BigDecimal("1250"), query.maxPrice);
    }
}
