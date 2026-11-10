package com.example.sowetomarketplace.data.repo;

import android.content.Context;
import com.example.sowetomarketplace.data.remote.*;
import com.google.gson.JsonObject;
import com.example.sowetomarketplace.auth.AccountValidator;
import com.example.sowetomarketplace.auth.PasswordHasher;
import com.example.sowetomarketplace.data.local.AccountEntity;
import com.example.sowetomarketplace.data.local.AppDatabase;
import com.example.sowetomarketplace.data.model.UserSession;
import java.util.UUID;
import java.util.Locale;

public class AccountRepository {
    public interface Callback { void complete(RepositoryResult<AccountEntity> result); }
    private static AccountRepository INSTANCE;
    private final AppDatabase database;
    private final PasswordHasher hasher;

    public static synchronized AccountRepository get(Context context) {
        if (INSTANCE == null) INSTANCE = new AccountRepository(AppDatabase.getDatabase(context));
        return INSTANCE;
    }
    public static synchronized void resetForTests() { INSTANCE = null; }
    public AccountRepository(AppDatabase database) { this(database, new PasswordHasher()); }
    AccountRepository(AppDatabase database, PasswordHasher hasher) { this.database = database; this.hasher = hasher; }

    public void register(UserSession.UserRole role, String email, String password,
                         String displayName, String storeName, Callback callback) {
        if (role == UserSession.UserRole.ADMIN) { callback.complete(RepositoryResult.failure(RepositoryResult.Code.ROLE_MISMATCH, "Administrator accounts require explicit setup")); return; }
        if (RemoteConfig.enabled()) { remoteAuth("/auth/register", role, email, password, displayName, storeName, callback); return; }
        String error = AccountValidator.validate(email, password, displayName, role, storeName);
        if (error != null) { callback.complete(RepositoryResult.failure(RepositoryResult.Code.VALIDATION, error)); return; }
        AppDatabase.databaseWriteExecutor.execute(() -> {
            try {
                String normalized = AccountValidator.normalizeEmail(email);
                if (database.accountDao().byEmailAndRole(normalized, role.name()) != null
                        || database.accountDao().byEmailAndRole(normalized, UserSession.UserRole.ADMIN.name()) != null) {
                    callback.complete(RepositoryResult.failure(RepositoryResult.Code.DUPLICATE_EMAIL,
                            "This email is already in use for this role or reserved for administration")); return;
                }
                PasswordHasher.Hash hash = hasher.create(password);
                AccountEntity account = new AccountEntity(UUID.randomUUID().toString(), normalized,
                        displayName.trim(), role.name(), role == UserSession.UserRole.SELLER ? storeName.trim() : null,
                        hash.saltBase64, hash.hashBase64, System.currentTimeMillis());
                database.accountDao().insert(account);
                callback.complete(RepositoryResult.success(account));
            } catch (RuntimeException errorValue) {
                callback.complete(RepositoryResult.failure(RepositoryResult.Code.DATABASE_FAILURE, "Unable to create account"));
            }
        });
    }

    public void signIn(UserSession.UserRole role, String email, String password, Callback callback) {
        if (RemoteConfig.enabled()) { remoteAuth("/auth/login", role, email, password, null, null, callback); return; }
        AppDatabase.databaseWriteExecutor.execute(() -> {
            String normalized = AccountValidator.normalizeEmail(email);
            String suppliedPassword = password == null ? "" : password;
            AccountEntity account = database.accountDao().byEmailAndRole(normalized, role.name());
            if (account == null) {
                AccountEntity other = database.accountDao().byEmail(normalized);
                if (other != null && hasher.verify(suppliedPassword, other.passwordSalt, other.passwordHash)) {
                    callback.complete(RepositoryResult.failure(RepositoryResult.Code.ROLE_MISMATCH,
                            "This email belongs to a " + other.role.toLowerCase(Locale.ROOT) + " account")); return;
                }
            }
            if (account == null || !hasher.verify(suppliedPassword, account.passwordSalt, account.passwordHash)) {
                callback.complete(RepositoryResult.failure(RepositoryResult.Code.INVALID_CREDENTIALS, "Email or password is incorrect")); return;
            }
            callback.complete(RepositoryResult.success(account));
        });
    }

    public void findById(String accountId, Callback callback) {
        if (RemoteConfig.enabled()) {
            AppDatabase.databaseWriteExecutor.execute(() -> {
                try {
                    String origin=RemoteConfig.baseUrl(), token=RemoteConfig.token();
                    AccountEntity account = RemoteSync.account(new RemoteApi(origin,token).request("GET", "/auth/me", null));
                    RemoteSync.ensureCurrent(origin,token);
                    if (!account.accountId.equals(accountId)) { callback.complete(RepositoryResult.failure(RepositoryResult.Code.INVALID_CREDENTIALS, "Sign in to this shared market")); return; }
                    database.accountDao().upsert(account); callback.complete(RepositoryResult.success(account));
                } catch (RuntimeException failure) { callback.complete(RemoteSync.failure(failure)); }
            }); return;
        }
        AppDatabase.databaseWriteExecutor.execute(() -> {
            AccountEntity account = accountId == null ? null : database.accountDao().byId(accountId);
            callback.complete(account == null
                    ? RepositoryResult.failure(RepositoryResult.Code.INVALID_CREDENTIALS, "Account no longer exists")
                    : RepositoryResult.success(account));
        });
    }
    private void remoteAuth(String path, UserSession.UserRole role, String email, String password,
                            String displayName, String storeName, Callback callback) {
        final OperationIdentity identity=OperationIdentity.capture();
        final String origin = identity.origin;
        AppDatabase.databaseWriteExecutor.execute(() -> {
            try {
                identity.requireCurrent();
                JsonObject body = new JsonObject(); body.addProperty("role", role.name()); body.addProperty("email", email);
                body.addProperty("password", password); body.addProperty("displayName", displayName); body.addProperty("storeName", storeName);
                JsonObject response = new RemoteApi(origin, "").request("POST", path, body).getAsJsonObject();
                identity.requireCurrent();
                AccountEntity account = RemoteSync.account(response.get("account"));
                if (!account.role.equals(role.name())) throw new IllegalStateException("This account uses a different role");
                database.accountDao().upsert(account); RemoteConfig.setToken(response.get("token").getAsString());
                callback.complete(RepositoryResult.success(account));
            } catch (RemoteApi.Failure failure) {
                callback.complete("/auth/register".equals(path) && failure.status == 409
                        ? RepositoryResult.failure(RepositoryResult.Code.DUPLICATE_EMAIL, failure.getMessage())
                        : RemoteSync.failure(failure));
            } catch (RuntimeException failure) { callback.complete(RemoteSync.failure(failure)); }
        });
    }

}
