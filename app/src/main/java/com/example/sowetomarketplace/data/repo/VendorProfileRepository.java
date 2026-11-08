package com.example.sowetomarketplace.data.repo;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import com.example.sowetomarketplace.data.local.AccountEntity;
import com.example.sowetomarketplace.data.local.AppDatabase;
import com.example.sowetomarketplace.data.remote.*;
import java.util.function.Consumer;

/** Public seller identity only. Private email and credential fields never leave this repository. */
public class VendorProfileRepository {
    public static final class Profile {
        public final String accountId, displayName, storeName;
        public final boolean verified;
        public Profile(String accountId, String displayName, String storeName, boolean verified) {
            this.accountId = accountId; this.displayName = displayName; this.storeName = storeName; this.verified = verified;
        }
    }
    private final AppDatabase database;
    private final Handler main = new Handler(Looper.getMainLooper());
    private VendorProfileRepository(Context context) { database = AppDatabase.getDatabase(context); }
    public static VendorProfileRepository get(Context context) { return new VendorProfileRepository(context.getApplicationContext()); }
    public void load(String accountId, Consumer<Profile> callback) {
        if (accountId == null || accountId.isEmpty()) { main.post(() -> callback.accept(null)); return; }
        if (RemoteConfig.enabled()) {
            String origin = RemoteConfig.baseUrl(), token = RemoteConfig.token();
            AppDatabase.databaseWriteExecutor.execute(() -> {
                Profile value;
                try {
                    value = RemoteApi.GSON.fromJson(new RemoteApi(origin, token).request("GET",
                            "/vendors/" + RemoteApi.segment(accountId), null), Profile.class);
                    RemoteSync.ensureCurrent(origin, token);
                } catch (RuntimeException failure) { value = null; }
                Profile result = value;
                main.post(() -> {
                    boolean current = origin.equals(RemoteConfig.baseUrl()) && token.equals(RemoteConfig.token());
                    callback.accept(current ? result : null);
                });
            });
            return;
        }
        AppDatabase.databaseWriteExecutor.execute(() -> {
            AccountEntity account = database.accountDao().byId(accountId);
            Profile profile = account != null && "SELLER".equals(account.role)
                    ? new Profile(account.accountId, account.displayName, account.storeName, account.verified) : null;
            main.post(() -> callback.accept(profile));
        });
    }
}
