package com.example.sowetomarketplace.data.model;

public class UserSession {

    public enum UserRole {
        CUSTOMER,
        SELLER,
        ADMIN
    }

    public static final String ADMIN_EMAIL = "admin@sowetomarketplace.com";
    public static final String ADMIN_PASSKEY = "ADMIN2025";

    private static UserSession INSTANCE;

    private UserRole role = UserRole.CUSTOMER;
    private String userName = "Lindiwe M.";
    private String email = "lindiwe@soweto.com";
    private String storeName = "Chikondi Woodworks";

    public static synchronized UserSession get() {
        if (INSTANCE == null) {
            INSTANCE = new UserSession();
        }
        return INSTANCE;
    }

    private UserSession() {}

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

    public void loginAsCustomer(String name, String email) {
        this.role = UserRole.CUSTOMER;
        this.userName = (name != null && !name.trim().isEmpty()) ? name : "Lindiwe M.";
        this.email = (email != null && !email.trim().isEmpty()) ? email : "buyer@soweto.com";
    }

    public void loginAsSeller(String name, String email, String storeName) {
        this.role = UserRole.SELLER;
        this.userName = (name != null && !name.trim().isEmpty()) ? name : "Chikondi Seller";
        this.email = (email != null && !email.trim().isEmpty()) ? email : "seller@soweto.com";
        this.storeName = (storeName != null && !storeName.trim().isEmpty()) ? storeName : "Chikondi Woodworks";
    }

    public void loginAsAdmin(String email) {
        this.role = UserRole.ADMIN;
        this.userName = "System Administrator";
        this.email = (email != null && !email.trim().isEmpty()) ? email : ADMIN_EMAIL;
    }

    public void logout() {
        this.role = UserRole.CUSTOMER;
        this.userName = "Guest User";
        this.email = "";
    }
}
