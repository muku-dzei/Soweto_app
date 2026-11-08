package com.example.sowetomarketplace.data.model;

import android.content.Context;
import android.content.SharedPreferences;
import com.example.sowetomarketplace.data.local.AccountEntity;
import com.example.sowetomarketplace.data.repo.AccountRepository;

public class UserSession {
    public enum UserRole { CUSTOMER, SELLER, ADMIN }
    public interface RestoreCallback { void complete(boolean restored); }
    private static UserSession INSTANCE;
    private static SharedPreferences preferences;
    private UserRole role = UserRole.CUSTOMER;
    private String accountId = "";
    private String userName = "Guest User";
    private String email = "";
    private String storeName = "";
    private boolean authenticated;
    private final androidx.lifecycle.MutableLiveData<String> sessionState = new androidx.lifecycle.MutableLiveData<>("");
    public androidx.lifecycle.LiveData<String> sessionChanges() { return sessionState; }
    private void emitSession() { String value = accountId + ":" + role.name() + ":" + authenticated; if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) sessionState.setValue(value); else sessionState.postValue(value); }

    public static synchronized UserSession get() { if (INSTANCE == null) INSTANCE = new UserSession(); return INSTANCE; }
    private UserSession() { loadPointer(); }
    public static synchronized void initialize(Context context) {
        preferences = context.getApplicationContext().getSharedPreferences("user_session", Context.MODE_PRIVATE);
        if (INSTANCE != null) INSTANCE.loadPointer();
    }
    private void loadPointer() {
        authenticated = false;
        if (preferences == null) return;
        accountId = preferences.getString("account_id", "");
        try { role = UserRole.valueOf(preferences.getString("role", UserRole.CUSTOMER.name())); }
        catch (IllegalArgumentException invalid) { clearPointer(); }
    }
    public void restore(AccountRepository repository, RestoreCallback callback) {
        if (accountId == null || accountId.isEmpty()) { callback.complete(false); return; }
        repository.findById(accountId, result -> {
            if (result.isSuccess() && result.value.role.equals(role.name())) { apply(result.value); callback.complete(true); }
            else { logout(); callback.complete(false); }
        });
    }
    public void authenticate(AccountEntity account) {
        apply(account);
        if (preferences != null) preferences.edit().putString("account_id", accountId).putString("role", role.name()).apply();
    }
    private void apply(AccountEntity account) {
        accountId = account.accountId; role = UserRole.valueOf(account.role);
        userName = account.displayName == null ? "Marketplace User" : account.displayName;
        email = account.normalizedEmail; storeName = account.storeName == null ? "" : account.storeName;
        authenticated = true; emitSession();
    }
    private void clearPointer() {
        accountId = ""; role = UserRole.CUSTOMER;
        if (preferences != null) preferences.edit().clear().apply();
    }
    public String getAccountId() { return accountId; }
    public UserRole getRole() { return role; }
    public String getUserName() { return userName; }
    public String getEmail() { return email; }
    public String getStoreName() { return storeName; }
    public boolean isCustomer() { return role == UserRole.CUSTOMER; }
    public boolean isAdmin() { return role == UserRole.ADMIN; }
    public boolean isSeller() { return role == UserRole.SELLER; }
    public boolean isAuthenticated() { return authenticated; }
    public void loginAsCustomer(String name, String email) { authenticate(new AccountEntity("legacy-customer-" + email, email, name, "CUSTOMER", null, "", "", 0)); }
    public void loginAsSeller(String name, String email, String storeName) { authenticate(new AccountEntity("legacy-seller-" + email, email, name, "SELLER", storeName, "", "", 0)); }
    public void logout() { com.example.sowetomarketplace.data.repo.CartRepository.get().detach(); com.example.sowetomarketplace.data.remote.RemoteConfig.clearToken(); authenticated = false; userName = "Guest User"; email = ""; storeName = ""; clearPointer(); emitSession(); }
}
