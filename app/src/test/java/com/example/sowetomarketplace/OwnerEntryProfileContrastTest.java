package com.example.sowetomarketplace;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;
import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.core.graphics.ColorUtils;
import com.example.sowetomarketplace.auth.RoleContract;
import com.example.sowetomarketplace.data.model.UserSession;
import com.google.android.material.card.MaterialCardView;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class) @Config(sdk=34)
public class OwnerEntryProfileContrastTest {
    @Before public void reset() { UserSession.get().logout(); }

    @Test @Config(qualifiers="night")
    public void customerSummaryRemainsReadableInNightMode() {
        UserSession.get().loginAsCustomer("Leolyn", "profile@example.invalid");
        ProfileActivity screen=Robolectric.buildActivity(ProfileActivity.class).setup().get();
        TextView row=screen.findViewById(R.id.textFavoriteCount);
        android.view.ViewParent parent=row.getParent();
        while (!(parent instanceof MaterialCardView)) parent=parent.getParent();
        MaterialCardView card=(MaterialCardView)parent;
        for (int id:new int[]{R.id.textFavoriteCount,R.id.textAddress,R.id.textOrderCount}) {
            TextView text=screen.findViewById(id);
            assertTrue("Profile summary must have readable text against its actual night card",
                ColorUtils.calculateContrast(text.getCurrentTextColor(),card.getCardBackgroundColor().getDefaultColor())>=4.5);
        }
    }
    @Test public void welcomeHidesAdminButtonButOwnerGestureOpensAdminLogin() {
        RoleSelectionActivity screen=Robolectric.buildActivity(RoleSelectionActivity.class).setup().get();
        assertFalse("Admin entry should not be a public welcome button",contains(screen.findViewById(android.R.id.content),"Market administrator"));
        int id=screen.getResources().getIdentifier("roleEmblem","id",screen.getPackageName());
        View emblem=screen.findViewById(id);assertNotNull(emblem);
        assertTrue(emblem.performLongClick());
        Intent next=shadowOf(screen).getNextStartedActivity();assertNotNull(next);
        assertEquals(com.example.sowetomarketplace.ui.login.LoginActivity.class.getName(),next.getComponent().getClassName());
        assertEquals(UserSession.UserRole.ADMIN,RoleContract.readRole(next));
        assertFalse("Opening owner sign-in must not authenticate anyone",UserSession.get().isAuthenticated());
    }
    private boolean contains(View view,String value) {
        if(view instanceof TextView && value.contentEquals(((TextView)view).getText()) && view.getVisibility()==View.VISIBLE)return true;
        if(view instanceof ViewGroup)for(int i=0;i<((ViewGroup)view).getChildCount();i++)if(contains(((ViewGroup)view).getChildAt(i),value))return true;
        return false;
    }
}
