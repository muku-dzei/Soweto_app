package com.example.sowetomarketplace;

import static org.junit.Assert.*;

import com.example.sowetomarketplace.data.model.UserSession;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ListingAndGuideTest {
    @Test public void listingValidationRequiresPositiveValuesAndFulfilment() {
        com.example.sowetomarketplace.ui.listing.ListingValidator validator = new com.example.sowetomarketplace.ui.listing.ListingValidator();
        assertFalse(validator.validate("", "20", "1", true, false).valid);
        assertFalse(validator.validate("Bowl", "-1", "1", true, false).valid);
        assertFalse(validator.validate("Bowl", "20", "-1", true, false).valid);
        assertFalse(validator.validate("Bowl", "20", "1", false, false).valid);
        assertTrue(validator.validate("Bowl", "20.50", "2", true, true).valid);
    }
    @Test public void visibleMarketplaceCopyUsesHumanAssistanceLanguage() {
        UserSession.get().loginAsSeller("Naledi", "seller@example.com", "Naledi Studio");
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        com.google.android.material.bottomnavigation.BottomNavigationView nav = activity.findViewById(R.id.bottomNav);
        nav.setSelectedItemId(R.id.tab_sell);
        android.content.Intent intent = shadowOf(activity).getNextStartedActivity();
        assertEquals(com.example.sowetomarketplace.ui.listing.NewListingActivity.class.getName(), intent.getComponent().getClassName());
        com.example.sowetomarketplace.ui.listing.NewListingActivity listing = Robolectric.buildActivity(
                com.example.sowetomarketplace.ui.listing.NewListingActivity.class).setup().get();
        assertFalse(((android.widget.TextView) listing.findViewById(R.id.textSuggestedCategory)).getText().toString().contains("AI"));
        assertFalse(((android.widget.TextView) listing.findViewById(R.id.textPriceGuidance)).getText().toString().contains("AI"));
    }
}
