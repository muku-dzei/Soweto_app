package com.example.sowetomarketplace;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.content.Intent;
import android.os.Looper;
import android.view.View;
import android.widget.EditText;
import com.example.sowetomarketplace.auth.RoleContract;
import com.example.sowetomarketplace.data.model.UserSession;
import com.example.sowetomarketplace.ui.login.LoginActivity;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class) @Config(sdk = 34)
public class LocalAccountUiTest {
    @Before public void reset() {
        com.example.sowetomarketplace.data.repo.AccountRepository.resetForTests();
        com.example.sowetomarketplace.data.local.AppDatabase.resetForTests();
        RuntimeEnvironment.getApplication().deleteDatabase("soweto_market_database");
        RuntimeEnvironment.getApplication().getSharedPreferences("user_session", 0).edit().clear().commit();
        UserSession.get().logout();
    }

    @Test public void customerCanSwitchToRegistrationAndCreateLocalAccount() throws Exception {
        Intent intent = new Intent(RuntimeEnvironment.getApplication(), LoginActivity.class);
        RoleContract.putRole(intent, UserSession.UserRole.CUSTOMER);
        LoginActivity login = Robolectric.buildActivity(LoginActivity.class, intent).setup().get();
        login.findViewById(R.id.tvSignUp).performClick();
        int displayId = login.getResources().getIdentifier("etDisplayName", "id", login.getPackageName());
        assertNotEquals(0, displayId);
        assertEquals(View.VISIBLE, login.findViewById(displayId).getVisibility());
        ((EditText) login.findViewById(displayId)).setText("Thandi Mokoena");
        ((EditText) login.findViewById(R.id.etEmail)).setText("thandi@example.com");
        ((EditText) login.findViewById(R.id.etPassword)).setText("market-pass-1");
        login.findViewById(R.id.btnSignIn).performClick();
        long end = System.currentTimeMillis() + 5000;
        while (!UserSession.get().isAuthenticated() && System.currentTimeMillis() < end) {
            shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(20);
        }
        assertTrue(UserSession.get().isAuthenticated());
        assertEquals("Thandi Mokoena", UserSession.get().getUserName());
        assertEquals(MainActivity.class.getName(), shadowOf(login).getNextStartedActivity().getComponent().getClassName());
    }
}
