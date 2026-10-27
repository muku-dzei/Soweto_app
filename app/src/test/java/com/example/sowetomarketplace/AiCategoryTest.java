package com.example.sowetomarketplace;

import com.example.sowetomarketplace.data.ai.MarketConnectAiService.ProductCategory;
import com.example.sowetomarketplace.data.ai.MarketConnectAiService;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class AiCategoryTest {
    @Test public void generatedLabelsRemainUsableForPriceAdvice() {
        assertEquals(ProductCategory.PRODUCE, ProductCategory.parse("Fresh produce"));
        assertEquals(ProductCategory.MEAT_AND_FISH, ProductCategory.parse("Meat & fish"));
        assertEquals(ProductCategory.CLOTHING, ProductCategory.parse("Fashion"));
        assertEquals(ProductCategory.GROCERIES, ProductCategory.parse("Food"));
    }

    @Test public void priceWordDoesNotMatchRiceCategory() {
        MarketConnectAiService.AIResult<MarketConnectAiService.SearchQuery> result =
                new MarketConnectAiService.LocalSearchParser().parse("price of wooden bowl");
        MarketConnectAiService.SearchQuery query =
                ((MarketConnectAiService.AIResult.Success<MarketConnectAiService.SearchQuery>) result).data();
        assertEquals(ProductCategory.HOME_DECOR, query.category);
    }
}
