package com.example.sowetomarketplace;

import static org.junit.Assert.*;

import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.sowetomarketplace.data.model.UserSession;
import com.google.android.material.bottomnavigation.BottomNavigationView;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MarketplaceUiTest {
    @Before public void customer() { UserSession.get().loginAsCustomer("Lindiwe", "buyer@example.com"); }

    @Test public void marketplaceUsesTwoColumnGridAndMarketGuideNavigation() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        RecyclerView products = activity.findViewById(R.id.productList);
        assertTrue(products.getLayoutManager() instanceof GridLayoutManager);
        assertEquals(2, ((GridLayoutManager) products.getLayoutManager()).getSpanCount());
        BottomNavigationView nav = activity.findViewById(R.id.bottomNav);
        assertEquals("Market Guide", nav.getMenu().findItem(R.id.tab_ask).getTitle().toString());
        assertFalse(nav.getMenu().findItem(R.id.tab_sell).isVisible());
    }
}
