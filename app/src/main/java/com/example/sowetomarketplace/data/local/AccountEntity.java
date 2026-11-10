package com.example.sowetomarketplace.data.local;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ColumnInfo;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "accounts", indices = {@Index(value = {"normalizedEmail", "role"}, unique = true)})
public class AccountEntity {
    @PrimaryKey @NonNull public String accountId;
    @NonNull public String normalizedEmail;
    public String displayName;
    @NonNull public String role;
    public String storeName;
    @NonNull public String passwordSalt;
    @NonNull public String passwordHash;
    public long createdAt;
    @ColumnInfo(defaultValue = "0") public boolean verified = false;

    public AccountEntity(@NonNull String accountId, @NonNull String normalizedEmail,
                         String displayName, @NonNull String role, String storeName,
                         @NonNull String passwordSalt, @NonNull String passwordHash, long createdAt) {
        this.accountId = accountId;
        this.normalizedEmail = normalizedEmail;
        this.displayName = displayName;
        this.role = role;
        this.storeName = storeName;
        this.passwordSalt = passwordSalt;
        this.passwordHash = passwordHash;
        this.createdAt = createdAt;
    }
}
