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
}
