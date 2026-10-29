package com.example.sowetomarketplace.auth;

import android.app.Activity;
import android.content.Intent;
import android.widget.Toast;

import com.example.sowetomarketplace.MainActivity;
import com.example.sowetomarketplace.data.model.UserSession;

public final class RoleGuard {
    private RoleGuard() {}

    public static boolean requireSeller(Activity activity) {
        if (UserSession.get().isAuthenticated() && UserSession.get().isSeller()) return true;
        Toast.makeText(activity, "A vendor account is required for that action.", Toast.LENGTH_LONG).show();
        Intent home = new Intent(activity, MainActivity.class);
        home.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        activity.startActivity(home);
        activity.finish();
        return false;
    }
}
