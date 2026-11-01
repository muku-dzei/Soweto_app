package com.example.sowetomarketplace.auth;

import android.content.Intent;

import com.example.sowetomarketplace.data.model.UserSession;

public final class RoleContract {
    public static final String EXTRA_ROLE = "com.example.sowetomarketplace.extra.USER_ROLE";

    private RoleContract() {}

    public static void putRole(Intent intent, UserSession.UserRole role) {
        if (intent != null && role != null) intent.putExtra(EXTRA_ROLE, role.name());
    }

    public static UserSession.UserRole readRole(Intent intent) {
        if (intent == null) return null;
        String value = intent.getStringExtra(EXTRA_ROLE);
        if (value == null) return null;
        try {
            UserSession.UserRole role = UserSession.UserRole.valueOf(value);
            return role == UserSession.UserRole.ADMIN ? null : role;
        } catch (IllegalArgumentException invalid) {
            return null;
        }
    }
}
