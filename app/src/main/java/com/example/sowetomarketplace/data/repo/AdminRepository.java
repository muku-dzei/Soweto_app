package com.example.sowetomarketplace.data.repo;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.MediatorLiveData;
import com.example.sowetomarketplace.auth.AccountValidator;
import com.example.sowetomarketplace.auth.PasswordHasher;
import com.example.sowetomarketplace.data.local.*;
import com.example.sowetomarketplace.data.model.UserSession;
import com.example.sowetomarketplace.data.remote.*;
import com.google.gson.JsonObject;
import com.google.gson.JsonElement;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Function;

/** Local administration. Every mutation checks the actor again inside its transaction. */
public class AdminRepository {
    private static AdminRepository INSTANCE;
    protected final AppDatabase database;
    private final MutableLiveData<String> status = new MutableLiveData<>("");
    private final Handler main = new Handler(Looper.getMainLooper());
    private boolean refreshQueued;
    public LiveData<String> status() { return status; }
    public AdminRepository(AppDatabase database) { this.database = database; }
    public static synchronized AdminRepository get(Context context) {
        if (INSTANCE == null) INSTANCE = new AdminRepository(AppDatabase.getDatabase(context));
        return INSTANCE;
    }
    public static synchronized void resetForTests() { INSTANCE = null; }

    public LiveData<List<AccountEntity>> accounts() { refresh(); return guarded(database.accountDao().accounts()); }
    public LiveData<List<CategoryEntity>> categories() { return guarded(database.categoryDao().all()); }
    public LiveData<List<ActivityEventEntity>> events() { return guarded(database.activityEventDao().recent()); }

    private <T> LiveData<List<T>> guarded(LiveData<List<T>> source) {
        UserSession session = UserSession.get();
        if (!session.isAuthenticated() || !session.isAdmin()) return new MutableLiveData<>(Collections.emptyList());
        String actor = session.getAccountId();
        MediatorLiveData<List<T>> result = new MediatorLiveData<>(Collections.emptyList());
        Runnable refresh = () -> {
            boolean allowed = session.isAuthenticated() && session.isAdmin() && actor.equals(session.getAccountId());
            List<T> rows = source.getValue();
            result.setValue(allowed && rows != null ? rows : Collections.emptyList());
        };
        result.addSource(source, rows -> refresh.run());
        result.addSource(session.sessionChanges(), ignored -> refresh.run());
        return result;
    }

    /** Explicit local demo bootstrap; public registration must never call this method. */
    public void setupFirstAdmin(String email, String password, String displayName,
                                Consumer<RepositoryResult<AccountEntity>> callback) {
        if (RemoteConfig.enabled()) {
            callback.accept(RepositoryResult.failure(RepositoryResult.Code.ROLE_MISMATCH,
                    "Shared market administrators are configured on the server. Sign in with that account."));
            return;
        }
        String error = AccountValidator.validate(email, password, displayName, UserSession.UserRole.ADMIN, null);
        if (error != null) { callback.accept(RepositoryResult.failure(RepositoryResult.Code.VALIDATION, error)); return; }
        AppDatabase.databaseWriteExecutor.execute(() -> {
            AtomicReference<RepositoryResult<AccountEntity>> result = new AtomicReference<>();
            try {
                PasswordHasher.Hash hash = new PasswordHasher().create(password);
                database.runInTransaction(() -> {
                    if (database.accountDao().countByRole("ADMIN") != 0) {
                        result.set(RepositoryResult.failure(RepositoryResult.Code.ROLE_MISMATCH, "An administrator already exists. Sign in with that account."));
                        return;
                    }
                    String normalized = AccountValidator.normalizeEmail(email);
                    if (database.accountDao().byEmail(normalized) != null) {
                        result.set(RepositoryResult.failure(RepositoryResult.Code.DUPLICATE_EMAIL, "An account already uses this email"));
                        return;
                    }
                    AccountEntity account = new AccountEntity(UUID.randomUUID().toString(), normalized,
                            displayName.trim(), "ADMIN", null, hash.saltBase64, hash.hashBase64, System.currentTimeMillis());
                    database.accountDao().insert(account);
                    event(account.accountId, "Created the first local administrator");
                    result.set(RepositoryResult.success(account));
                });
            } catch (RuntimeException failure) {
                result.set(RepositoryResult.failure(RepositoryResult.Code.DATABASE_FAILURE, "Unable to create administrator"));
            }
            callback.accept(result.get());
        });
    }

    public void setVerified(String sellerId, boolean verified, Consumer<RepositoryResult<Boolean>> callback) {
        if (sellerId == null || sellerId.trim().isEmpty()) {
            deliver(callback, RepositoryResult.failure(RepositoryResult.Code.VALIDATION, "Choose an existing vendor account")); return;
        }
        if (RemoteConfig.enabled()) {
            JsonObject body = new JsonObject(); body.addProperty("verified", verified);
            remoteAction("PUT", "/admin/sellers/" + RemoteApi.segment(sellerId) + "/verification", body,
                    json -> true, callback); return;
        }
        adminAction(callback, actor -> {
            if (database.accountDao().updateVerified(sellerId, verified) != 1)
                return RepositoryResult.failure(RepositoryResult.Code.VALIDATION, "Choose an existing vendor account");
            event(actor.accountId, (verified ? "Verified vendor " : "Removed verification from vendor ") + sellerId);
            return RepositoryResult.success(true);
        });
    }

    public void addCategory(String name, Consumer<RepositoryResult<CategoryEntity>> callback) {
        if (RemoteConfig.enabled()) {
            JsonObject body = new JsonObject(); body.addProperty("name", name == null ? "" : name.trim());
            remoteAction("POST", "/admin/categories", body,
                    json -> RemoteApi.GSON.fromJson(json, CategoryEntity.class), callback); return;
        }
        adminAction(callback, actor -> {
            String clean = name == null ? "" : name.trim();
            if (clean.isEmpty() || clean.length() > 80)
                return RepositoryResult.failure(RepositoryResult.Code.VALIDATION, "Enter a category name of 1–80 characters");
            if (database.categoryDao().byName(clean) != null)
                return RepositoryResult.failure(RepositoryResult.Code.VALIDATION, "That category already exists");
            CategoryEntity category = new CategoryEntity(UUID.randomUUID().toString(), clean);
            database.categoryDao().upsert(category);
            event(actor.accountId, "Added category: " + clean);
            return RepositoryResult.success(category);
        });
    }

    public void deleteCategory(String id, Consumer<RepositoryResult<Boolean>> callback) {
        if (id == null || id.trim().isEmpty()) {
            deliver(callback, RepositoryResult.failure(RepositoryResult.Code.VALIDATION, "Choose an existing category")); return;
        }
        if (RemoteConfig.enabled()) {
            remoteAction("DELETE", "/admin/categories/" + RemoteApi.segment(id), null,
                    json -> true, callback); return;
        }
        adminAction(callback, actor -> {
            if (database.categoryDao().delete(id) != 1)
                return RepositoryResult.failure(RepositoryResult.Code.VALIDATION, "Category no longer exists");
            event(actor.accountId, "Deleted category: " + id);
            return RepositoryResult.success(true);
        });
    }

    private <T> void adminAction(Consumer<RepositoryResult<T>> callback,
                                Function<AccountEntity, RepositoryResult<T>> action) {
        String actorId = UserSession.get().getAccountId();
        AppDatabase.databaseWriteExecutor.execute(() -> {
            AtomicReference<RepositoryResult<T>> result = new AtomicReference<>();
            try {
                database.runInTransaction(() -> {
                    UserSession session = UserSession.get();
                    AccountEntity actor = database.accountDao().byId(actorId);
                    if (!session.isAuthenticated() || !session.isAdmin() || !actorId.equals(session.getAccountId())
                            || actor == null || !"ADMIN".equals(actor.role)) {
                        result.set(RepositoryResult.failure(RepositoryResult.Code.ROLE_MISMATCH, "An administrator account is required"));
                        return;
                    }
                    result.set(action.apply(actor));
                });
            } catch (RuntimeException failure) {
                result.set(RepositoryResult.failure(RepositoryResult.Code.DATABASE_FAILURE, "Unable to save administrator action"));
            }
            callback.accept(result.get());
        });
    }

    public synchronized void refresh() {
        UserSession user = UserSession.get();
        if (!RemoteConfig.enabled() || !user.isAuthenticated() || !user.isAdmin() || RemoteConfig.token().isEmpty() || refreshQueued) return;
        refreshQueued = true;
        String origin = RemoteConfig.baseUrl(), token = RemoteConfig.token(), actor = user.getAccountId();
        if (Looper.myLooper() == Looper.getMainLooper()) status.setValue("Loading shared administration…");
        else status.postValue("Loading shared administration…");
        AppDatabase.databaseWriteExecutor.execute(() -> {
            try {
                RemoteSync.ensureCurrent(origin, token);
                JsonObject overview = new RemoteApi(origin, token).request("GET", "/admin/overview", null).getAsJsonObject();
                ensureAdmin(origin, token, actor);
                cacheOverview(overview);
                status.postValue("");
            } catch (RuntimeException failure) { status.postValue(failure.getMessage()); }
            finally { synchronized (this) { refreshQueued = false; } }
        });
    }

    private <T> void remoteAction(String method, String path, JsonObject body,
                                  Function<JsonElement, T> parse, Consumer<RepositoryResult<T>> callback) {
        UserSession user = UserSession.get();
        String origin = RemoteConfig.baseUrl(), token = RemoteConfig.token(), actor = user.getAccountId();
        if (!user.isAuthenticated() || !user.isAdmin() || token.isEmpty()) {
            deliver(callback, RepositoryResult.failure(RepositoryResult.Code.ROLE_MISMATCH, "Sign in as a shared market administrator"));
            return;
        }
        AppDatabase.databaseWriteExecutor.execute(() -> {
            try {
                ensureAdmin(origin, token, actor);
                RemoteApi api = new RemoteApi(origin, token);
                JsonElement response = api.request(method, path, body);
                ensureAdmin(origin, token, actor);
                T value = parse.apply(response);
                JsonObject overview = api.request("GET", "/admin/overview", null).getAsJsonObject();
                ensureAdmin(origin, token, actor);
                cacheOverview(overview);
                status.postValue("");
                deliver(callback, RepositoryResult.success(value));
            } catch (RuntimeException failure) {
                status.postValue(failure.getMessage()); deliver(callback, RemoteSync.failure(failure));
            }
        });
    }
    private void cacheOverview(JsonObject overview) {
        database.runInTransaction(() -> {
            database.categoryDao().clearAll();
            RemoteSync.cacheAdmin(database, overview);
        });
    }
    private void ensureAdmin(String origin, String token, String actor) {
        RemoteSync.ensureCurrent(origin, token);
        UserSession user = UserSession.get();
        if (!user.isAuthenticated() || !user.isAdmin() || !actor.equals(user.getAccountId()))
            throw new RemoteApi.Failure(401, "Administrator account changed. Open administration again.");
    }
    private <T> void deliver(Consumer<RepositoryResult<T>> callback, RepositoryResult<T> result) {
        if (Looper.myLooper() == Looper.getMainLooper()) callback.accept(result);
        else main.post(() -> callback.accept(result));
    }

    private void event(String actor, String action) {
        database.activityEventDao().insert(new ActivityEventEntity(UUID.randomUUID().toString(), actor, action, System.currentTimeMillis()));
    }
}
