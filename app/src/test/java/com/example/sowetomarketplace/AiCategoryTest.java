package com.example.sowetomarketplace;

import com.example.sowetomarketplace.data.ai.MarketConnectAiService.ProductCategory;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class AiCategoryTest {
    @Test public void generatedLabelsRemainUsableForPriceAdvice() {
        assertEquals(ProductCategory.PRODUCE, ProductCategory.parse("Fresh produce"));
        assertEquals(ProductCategory.MEAT_AND_FISH, ProductCategory.parse("Meat & fish"));
        assertEquals(ProductCategory.CLOTHING, ProductCategory.parse("Fashion"));
        assertEquals(ProductCategory.GROCERIES, ProductCategory.parse("Food"));
    }
}
