package com.example.sowetomarketplace.data.model;

import android.content.Context;
import android.content.SharedPreferences;

public class UserSession {

    public enum UserRole {
        CUSTOMER,
        SELLER,
        ADMIN
    }

    private static UserSession INSTANCE;
    private static SharedPreferences preferences;

    private UserRole role = UserRole.CUSTOMER;
    private String userName = "Lindiwe M.";
    private String email = "lindiwe@soweto.com";
    private String storeName = "Chikondi Woodworks";
    private boolean authenticated;

    public static synchronized UserSession get() {
        if (INSTANCE == null) {
            INSTANCE = new UserSession();
        }
        return INSTANCE;
    }

    private UserSession() {
        restore();
    }

    public static synchronized void initialize(Context context) {
        preferences = context.getApplicationContext().getSharedPreferences("user_session", Context.MODE_PRIVATE);
        if (INSTANCE != null) INSTANCE.restore();
    }

    private void restore() {
        if (preferences == null) return;
        authenticated = preferences.getBoolean("authenticated", false);
        try {
            role = UserRole.valueOf(preferences.getString("role", UserRole.CUSTOMER.name()));
        } catch (IllegalArgumentException invalid) {
            role = UserRole.CUSTOMER;
            authenticated = false;
        }
        userName = preferences.getString("user_name", authenticated ? "Lindiwe M." : "Guest User");
        email = preferences.getString("email", "");
        storeName = preferences.getString("store_name", "Chikondi Woodworks");
    }

    private void persist() {
        if (preferences == null) return;
        preferences.edit()
                .putBoolean("authenticated", authenticated)
                .putString("role", role.name())
                .putString("user_name", userName)
                .putString("email", email)
                .putString("store_name", storeName)
                .apply();
    }

    public UserRole getRole() {
        return role;
    }

    public String getUserName() {
        return userName;
    }

    public String getEmail() {
        return email;
    }

    public String getStoreName() {
        return storeName;
    }

    public boolean isCustomer() {
        return role == UserRole.CUSTOMER;
    }

    public boolean isSeller() {
        return role == UserRole.SELLER;
    }

    public boolean isAdmin() {
        return role == UserRole.ADMIN;
    }

    public boolean isAuthenticated() {
        return authenticated;
    }

    public void loginAsCustomer(String name, String email) {
        this.role = UserRole.CUSTOMER;
        this.userName = (name != null && !name.trim().isEmpty()) ? name : "Lindiwe M.";
        this.email = (email != null && !email.trim().isEmpty()) ? email : "buyer@soweto.com";
        this.authenticated = true;
        persist();
    }

    public void loginAsSeller(String name, String email, String storeName) {
        this.role = UserRole.SELLER;
        this.userName = (name != null && !name.trim().isEmpty()) ? name : "Chikondi Seller";
        this.email = (email != null && !email.trim().isEmpty()) ? email : "seller@soweto.com";
        this.storeName = (storeName != null && !storeName.trim().isEmpty()) ? storeName : "Chikondi Woodworks";
        this.authenticated = true;
        persist();
    }

    public void loginAsAdmin(String email) {
        this.role = UserRole.ADMIN;
        this.userName = "System Administrator";
        this.email = (email != null && !email.trim().isEmpty()) ? email : "";
        this.authenticated = true;
        persist();
    }

    public void logout() {
        this.role = UserRole.CUSTOMER;
        this.userName = "Guest User";
        this.email = "";
        this.authenticated = false;
        persist();
    }
}
