package com.example.sowetomarketplace;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.content.Intent;
import android.view.View;

import com.example.sowetomarketplace.data.model.UserSession;
import com.google.android.material.bottomnavigation.BottomNavigationView;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class RoleAccessTest {
    @Before public void resetSession() {
        RuntimeEnvironment.getApplication().getSharedPreferences("user_session", 0).edit().clear().commit();
        UserSession.get().logout();
    }

    @Test public void customerChoiceOpensPackagedCustomerOnlyLogin() {
        RoleSelectionActivity roles = Robolectric.buildActivity(RoleSelectionActivity.class).setup().get();
        roles.findViewById(R.id.customerButton).performClick();

        Intent next = shadowOf(roles).getNextStartedActivity();
        assertEquals(com.example.sowetomarketplace.ui.login.LoginActivity.class.getName(),
                next.getComponent().getClassName());

        com.example.sowetomarketplace.ui.login.LoginActivity login = Robolectric
                .buildActivity(com.example.sowetomarketplace.ui.login.LoginActivity.class, next)
                .setup().get();
        assertEquals("Customer Sign In", login.<android.widget.TextView>findViewById(R.id.tvRoleHeader).getText().toString());
        assertEquals(View.GONE, login.findViewById(R.id.tilExtraField).getVisibility());
        int toggleId = login.getResources().getIdentifier("toggleGroupRoles", "id", login.getPackageName());
        assertTrue(toggleId == 0 || login.findViewById(toggleId) == null);
    }

    @Test public void vendorChoiceOpensPackagedVendorOnlyLogin() {
        RoleSelectionActivity roles = Robolectric.buildActivity(RoleSelectionActivity.class).setup().get();
        roles.findViewById(R.id.vendorButton).performClick();
        Intent next = shadowOf(roles).getNextStartedActivity();

        com.example.sowetomarketplace.ui.login.LoginActivity login = Robolectric
                .buildActivity(com.example.sowetomarketplace.ui.login.LoginActivity.class, next)
                .setup().get();
        assertEquals("Vendor Sign In", login.<android.widget.TextView>findViewById(R.id.tvRoleHeader).getText().toString());
        assertEquals(View.VISIBLE, login.findViewById(R.id.tilExtraField).getVisibility());
        int toggleId = login.getResources().getIdentifier("toggleGroupRoles", "id", login.getPackageName());
        assertTrue(toggleId == 0 || login.findViewById(toggleId) == null);
    }

    @Test public void missingRoleReturnsToRoleSelection() {
        com.example.sowetomarketplace.ui.login.LoginActivity login = Robolectric
                .buildActivity(com.example.sowetomarketplace.ui.login.LoginActivity.class)
                .setup().get();
        Intent next = shadowOf(login).getNextStartedActivity();
        assertNotNull(next);
        assertEquals(RoleSelectionActivity.class.getName(), next.getComponent().getClassName());
        assertTrue(login.isFinishing());
    }

    @Test public void customerNavigationHasNoSellOrShelfEntry() {
        UserSession.get().loginAsCustomer("Lindiwe", "buyer@example.com");
        MainActivity main = Robolectric.buildActivity(MainActivity.class).setup().get();
        BottomNavigationView nav = main.findViewById(R.id.bottomNav);
        assertFalse(nav.getMenu().findItem(R.id.tab_sell).isVisible());
        assertEquals("Profile", nav.getMenu().findItem(R.id.tab_profile).getTitle().toString());
    }

    @Test public void sellerNavigationIncludesSellAndStore() {
        UserSession.get().loginAsSeller("Naledi", "seller@example.com", "Naledi Studio");
        MainActivity main = Robolectric.buildActivity(MainActivity.class).setup().get();
        BottomNavigationView nav = main.findViewById(R.id.bottomNav);
        assertTrue(nav.getMenu().findItem(R.id.tab_sell).isVisible());
        assertEquals("My Store", nav.getMenu().findItem(R.id.tab_profile).getTitle().toString());
    }

    @Test public void signedInRoleRestoresAfterSessionSingletonIsRecreated() throws Exception {
        UserSession.get().loginAsSeller("Naledi", "seller@example.com", "Naledi Studio");
        java.lang.reflect.Field instance = UserSession.class.getDeclaredField("INSTANCE");
        instance.setAccessible(true);
        instance.set(null, null);

        assertTrue(UserSession.get().isAuthenticated());
        assertTrue(UserSession.get().isSeller());
        assertEquals("Naledi Studio", UserSession.get().getStoreName());
    }
}
