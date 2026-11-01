package com.example.sowetomarketplace.auth;

import com.example.sowetomarketplace.data.model.UserSession;
import java.util.Locale;
import java.util.regex.Pattern;

public final class AccountValidator {
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private AccountValidator() {}

    public static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    public static String validate(String email, String password, String displayName,
                                  UserSession.UserRole role, String storeName) {
        if (!EMAIL.matcher(normalizeEmail(email)).matches()) return "Enter a valid email address";
        if (password == null || password.length() < 8) return "Password must contain at least 8 characters";
        if (displayName == null || displayName.trim().isEmpty()) return "Display name is required";
        if (role == null) return "Choose Customer or Vendor";
        if (role == UserSession.UserRole.SELLER && (storeName == null || storeName.trim().isEmpty())) return "Store name is required";
        return null;
    }
}
